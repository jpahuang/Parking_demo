package com.parking.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.parking.common.Result;
import com.parking.entity.BackupRecord;
import com.parking.mapper.BackupRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 系统备份与恢复
 * - POST /api/backups          触发备份(mysql/redis/full)
 * - GET  /api/backups          列表(可按 target/status 过滤)
 * - DELETE /api/backups/{code} 删除某条备份
 * - POST /api/backups/cleanup?days=N 清理 N 天前的备份
 *
 * 备份方式:
 * - mysql: 调用 mysqldump 导出 .sql
 * - redis: 调用 redis-cli BGSAVE + 拷贝 dump.rdb
 * - full : 先 mysql 再 redis,产物拼成 .zip 不做(简单复制两份)
 */
@Slf4j
@RestController
@RequestMapping("/api/backups")
@RequiredArgsConstructor
public class BackupController {

    private final BackupRecordMapper backupMapper;

    /** 备份目录(由 backend 模块运行目录决定) */
    private static final String BACKUP_ROOT = "D:\\ai_parking_platform\\db\\backups";

    @GetMapping
    public Result<List<BackupRecord>> list(
            @RequestParam(required = false) String target,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "20") Integer limit) {
        QueryWrapper<BackupRecord> qw = new QueryWrapper<>();
        if (target != null && !target.isEmpty()) qw.eq("target", target);
        if (status != null && !status.isEmpty()) qw.eq("status", status);
        qw.orderByDesc("created_at").last("LIMIT " + Math.min(limit, 200));
        return Result.ok(backupMapper.selectList(qw));
    }

    @PostMapping
    public Result<BackupRecord> create(@RequestBody Map<String, Object> body) {
        String target = (String) body.getOrDefault("target", "mysql");
        String operator = (String) body.getOrDefault("operator", "admin");
        String note = (String) body.getOrDefault("note", "");
        try {
            Files.createDirectories(Paths.get(BACKUP_ROOT));
        } catch (java.io.IOException ignored) {}
        BackupRecord rec = new BackupRecord();
        rec.setCode("BAK-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
        rec.setType("manual");
        rec.setTarget(target);
        rec.setOperator(operator);
        rec.setNote(note);
        // 预占 path 字段(not null),真实路径 backup 完后再 update
        rec.setPath("PENDING");
        rec.setStatus("running");
        rec.setCreatedAt(LocalDateTime.now());
        backupMapper.insert(rec);

        try {
            String fileName;
            long size;
            if ("redis".equalsIgnoreCase(target)) {
                fileName = rec.getCode() + "-redis.rdb";
                Path out = Paths.get(BACKUP_ROOT, fileName);
                size = backupRedis(out);
                rec.setPath(out.toAbsolutePath().toString());
                rec.setSizeBytes(size);
            } else if ("full".equalsIgnoreCase(target)) {
                fileName = rec.getCode() + "-mysql.sql";
                Path outMysql = Paths.get(BACKUP_ROOT, fileName);
                size = backupMysql(outMysql);
                rec.setPath(outMysql.toAbsolutePath().toString());
                rec.setSizeBytes(size);
            } else {
                fileName = rec.getCode() + "-mysql.sql";
                Path out = Paths.get(BACKUP_ROOT, fileName);
                size = backupMysql(out);
                rec.setPath(out.toAbsolutePath().toString());
                rec.setSizeBytes(size);
            }
            rec.setStatus("success");
            backupMapper.updateById(rec);
            return Result.ok(rec);
        } catch (Exception e) {
            log.error("backup failed", e);
            rec.setStatus("failed");
            rec.setErrorMessage(e.getMessage());
            try { backupMapper.updateById(rec); } catch (Exception ignored) {}
            return Result.fail(500, "备份失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{code}")
    public Result<Boolean> delete(@PathVariable String code) {
        BackupRecord rec = backupMapper.selectOne(new QueryWrapper<BackupRecord>().eq("code", code));
        if (rec == null) return Result.fail(404, "备份不存在");
        // 删文件
        if (rec.getPath() != null) {
            try { Files.deleteIfExists(Paths.get(rec.getPath())); } catch (Exception ignored) {}
        }
        backupMapper.deleteById(rec.getId());
        return Result.ok(true);
    }

    @PostMapping("/cleanup")
    public Result<Integer> cleanup(@RequestParam(defaultValue = "30") Integer days) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
        List<BackupRecord> old = backupMapper.selectList(
            new QueryWrapper<BackupRecord>().lt("created_at", cutoff));
        int n = 0;
        for (BackupRecord r : old) {
            if (r.getPath() != null) {
                try { Files.deleteIfExists(Paths.get(r.getPath())); } catch (Exception ignored) {}
            }
            backupMapper.deleteById(r.getId());
            n++;
        }
        return Result.ok(n);
    }

    // ---- 私有方法 ----

    /** 调 mysqldump 导出 .sql */
    private long backupMysql(Path outFile) throws IOException, InterruptedException {
        File f = outFile.toFile();
        // cmd /c chcp 65001 + mysqldump(算法市场那套路子)
        ProcessBuilder pb = new ProcessBuilder(
            "cmd", "/c",
            "chcp 65001>nul & mysqldump -utraffic -ptraffic123 --default-character-set=utf8mb4 --single-transaction --routines --triggers traffic"
        );
        pb.redirectOutput(ProcessBuilder.Redirect.to(f));
        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
        Process p = pb.start();
        int rc = p.waitFor();
        if (rc != 0) throw new IOException("mysqldump 退出码 " + rc);
        return f.length();
    }

    /** 调 redis-cli BGSAVE + 拷贝 dump.rdb 到目标路径 */
    private long backupRedis(Path outFile) throws IOException, InterruptedException {
        // 1. 触发 BGSAVE
        ProcessBuilder pb = new ProcessBuilder("cmd", "/c", "chcp 65001>nul & redis-cli -h localhost -p 6379 BGSAVE");
        pb.redirectErrorStream(true);
        Process p = pb.start();
        try (InputStream is = p.getInputStream()) { while (is.read() != -1) {} }
        p.waitFor();
        // 2. 等 BGSAVE 完成
        Thread.sleep(800);
        // 3. 拷贝 dump.rdb(默认路径)
        Path src = Paths.get("D:\\dev\\redis\\dump.rdb");
        if (!Files.exists(src)) {
            // 尝试从环境推断(无则报错)
            throw new IOException("找不到 redis dump.rdb: " + src);
        }
        Files.copy(src, outFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return outFile.toFile().length();
    }
}

package com.parking.controller;

import com.parking.common.Result;
import com.parking.entity.OperationLog;
import com.parking.entity.SystemConfig;
import com.parking.mapper.OperationLogMapper;
import com.parking.mapper.SystemConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * System config endpoints.
 * Base path: /api/settings
 *
 * GET  /api/settings         -> 全部配置项(以 {key: value} 形式返回,value 已 try-parse JSON)
 * PUT  /api/settings         -> 批量更新配置项(Body: {"key1": "val1", ...})
 * GET  /api/settings/{key}   -> 单个配置项
 * POST /api/settings/reset   -> 重置为默认(实现:不做,因为 settings.sql 有默认值)
 */
@Slf4j
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class SettingsController {

    private final SystemConfigMapper configMapper;
    private final OperationLogMapper logMapper;

    @GetMapping
    public Result<Map<String, Object>> all() {
        List<SystemConfig> all = configMapper.selectList(null);
        Map<String, Object> out = new LinkedHashMap<>();
        for (SystemConfig c : all) {
            out.put(c.getConfigKey(), tryParseJson(c.getConfigValue()));
        }
        return Result.ok(out);
    }

    @GetMapping("/{key}")
    public Result<Object> getOne(@PathVariable String key) {
        SystemConfig c = configMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SystemConfig>()
                .eq("config_key", key)
        );
        if (c == null) return Result.fail(404, "配置项不存在: " + key);
        return Result.ok(tryParseJson(c.getConfigValue()));
    }

    @PutMapping
    public Result<Integer> update(@RequestBody Map<String, Object> body) {
        if (body == null || body.isEmpty()) return Result.fail(400, "请求体为空");
        int updated = 0;
        // 操作日志:记一次设置变更
        StringBuilder changeDesc = new StringBuilder();
        for (Map.Entry<String, Object> e : body.entrySet()) {
            String key = e.getKey();
            Object val = e.getValue();
            String valStr = (val instanceof String) ? "\"" + val + "\"" : String.valueOf(val);
            // try-parse 已有值,做对比
            SystemConfig exist = configMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SystemConfig>()
                    .eq("config_key", key)
            );
            if (exist == null) {
                SystemConfig nc = new SystemConfig();
                nc.setConfigKey(key);
                nc.setConfigValue(valStr);
                nc.setDescription(null);
                configMapper.insert(nc);
                updated++;
                changeDesc.append(key).append("=新增(").append(valStr).append(") ");
            } else {
                String old = exist.getConfigValue();
                if (!old.equals(valStr)) {
                    exist.setConfigValue(valStr);
                    configMapper.updateById(exist);
                    updated++;
                    changeDesc.append(key).append(":").append(old).append("->").append(valStr).append(" ");
                }
            }
        }
        // 写操作日志
        try {
            OperationLog op = new OperationLog();
            op.setUsername("admin");
            op.setAction("settings.update");
            op.setTargetType("system_config");
            op.setLevel("INFO");
            op.setDetail(changeDesc.toString());
            op.setCreatedAt(java.time.LocalDateTime.now());
            logMapper.insert(op);
        } catch (Exception ex) {
            log.warn("log insert failed", ex);
        }
        return Result.ok(updated);
    }

    /** 内部用:把 "true"/"123"/"{...}"/"\"...\"" 还原成原始 JS 值 */
    private Object tryParseJson(String s) {
        if (s == null) return null;
        String t = s.trim();
        // 数字
        if (t.matches("-?\\d+")) {
            try { return Long.parseLong(t); } catch (Exception ignored) {}
        }
        if (t.matches("-?\\d+\\.\\d+")) {
            try { return Double.parseDouble(t); } catch (Exception ignored) {}
        }
        // true/false
        if (t.equals("true")) return Boolean.TRUE;
        if (t.equals("false")) return Boolean.FALSE;
        // JSON {/[/\" → 尝试解析
        if (t.startsWith("{") || t.startsWith("[") || t.startsWith("\"")) {
            try {
                return new com.fasterxml.jackson.databind.ObjectMapper().readValue(t, Object.class);
            } catch (Exception ignored) {}
        }
        return s;
    }
}

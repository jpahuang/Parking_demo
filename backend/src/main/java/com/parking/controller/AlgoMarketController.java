package com.parking.controller;

import com.parking.common.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Algorithm marketplace — dynamically loads user Python algorithms.
 * Any .py file in D:\ai_parking_platform\backend\algorithms\ with META + run() is auto-discovered.
 */
@Slf4j
@RestController
@RequestMapping("/api/algo/market")
@RequiredArgsConstructor
public class AlgoMarketController {

    private static final String PYTHON_EXE = "D:\\Users\\76507\\.local\\pyenv\\Scripts\\python.exe";
    private static final String RUNNER_SCRIPT = "D:\\ai_parking_platform\\backend\\algorithms\\runner.py";
    private static final String ALGO_DIR = "D:\\ai_parking_platform\\backend\\algorithms";

    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list() {
        ProcessBuilder pb = buildProcess("list");
        return Result.ok(runPython(pb));
    }

    /** Upload a Python algorithm file to algorithms/ directory */
    @PostMapping("/upload")
    public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) return Result.fail(400, "文件为空");
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.endsWith(".py")) return Result.fail(400, "只支持 .py 文件");
        // 安全检查:禁止路径分隔符
        if (filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            return Result.fail(400, "文件名非法");
        }
        java.nio.file.Path dest = java.nio.file.Paths.get(ALGO_DIR).resolve(filename);
        Files.write(dest, file.getBytes());
        log.info("Uploaded algorithm: {}", filename);
        return Result.ok(Map.of("filename", filename, "size", file.getSize(), "path", dest.toString()));
    }

    /** Delete a user-uploaded algorithm file */
    @DeleteMapping("/{filename:.+}")
    public Result<Void> delete(@PathVariable String filename) {
        if (filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            return Result.fail(400, "文件名非法");
        }
        java.nio.file.Path target = java.nio.file.Paths.get(ALGO_DIR).resolve(filename);
        try {
            Files.deleteIfExists(target);
            return Result.ok();
        } catch (IOException e) {
            return Result.fail(500, "删除失败: " + e.getMessage());
        }
    }

    @GetMapping("/{code}")
    public Result<Map<String, Object>> getOne(@PathVariable String code) {
        var list = list().getData();
        for (var algo : list) {
            if (code.equals(algo.get("code"))) return Result.ok(algo);
        }
        return Result.fail(404, "Algorithm '" + code + "' not found");
    }

    @PostMapping("/{code}/run")
    public Result<Map<String, Object>> run(@PathVariable String code, @RequestBody Map<String, Object> params) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
            String paramsJson = om.writeValueAsString(params != null ? params : Map.of());

            // 用 cmd /c 强制 chcp 65001 (UTF-8 code page),解决 Windows Python stdout GBK 问题
            ProcessBuilder pb = buildProcess("run", code);
            Process proc = pb.start();

            proc.getOutputStream().write(paramsJson.getBytes(StandardCharsets.UTF_8));
            proc.getOutputStream().close();

            String output;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line).append("\n");
                output = sb.toString();
            }

            int exit = proc.waitFor();
            if (exit != 0) {
                return Result.fail(500, "Algorithm '" + code + "' exited with code " + exit + ":\n" + output);
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = om.readValue(output, Map.class);
            return Result.ok(parsed);
        } catch (Exception e) {
            log.error("Run algorithm {} failed", code, e);
            return Result.fail(500, "Run failed: " + e.getMessage());
        }
    }

    private ProcessBuilder buildProcess(String... args) {
        // 通过 cmd /c chcp 65001 强制 UTF-8 console code page
        // 然后调 python utf-8 mode
        java.util.List<String> cmd = new java.util.ArrayList<>();
        cmd.add("cmd.exe");
        cmd.add("/c");
        cmd.add("chcp");
        cmd.add("65001");
        cmd.add(">nul");
        cmd.add("&&");
        cmd.add("set");
        cmd.add("PYTHONIOENCODING=utf-8");
        cmd.add("&&");
        cmd.add(PYTHON_EXE);
        cmd.add("-X");
        cmd.add("utf8");
        cmd.add(RUNNER_SCRIPT);
        for (String a : args) cmd.add(a);
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        return pb;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> runPython(ProcessBuilder pb) {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            Process proc = pb.start();
            String output;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                output = sb.toString();
            }
            int exit = proc.waitFor();
            if (exit != 0) {
                log.warn("runner.py list exited {}: {}", exit, output);
                return result;
            }
            com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
            result = om.readValue(output, List.class);
        } catch (Exception e) {
            log.warn("runPython failed: {}", e.getMessage());
        }
        return result;
    }
}

package com.parking.controller;

import com.parking.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Health check + dashboard summary endpoint.
 * 探测 MySQL / Redis / WebSocket 等子系统的连通性。
 */
@Slf4j
@RestController
public class HealthController {

    @Autowired(required = false)
    private DataSource dataSource;

    @GetMapping("/api/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("service", "AI Parking Induction Platform");
        data.put("version", "0.1.0");
        data.put("time", LocalDateTime.now().toString());
        // 顺手探测子组件
        data.put("db", probeDb());
        data.put("redis", probeRedis());
        return Result.ok(data);
    }

    @GetMapping("/api/health/db")
    public Result<Map<String, Object>> db() {
        return Result.ok(probeDb());
    }

    @GetMapping("/api/health/redis")
    public Result<Map<String, Object>> redis() {
        return Result.ok(probeRedis());
    }

    private Map<String, Object> probeDb() {
        Map<String, Object> out = new LinkedHashMap<>();
        long t0 = System.currentTimeMillis();
        if (dataSource == null) { out.put("ok", false); out.put("error", "no datasource"); return out; }
        try (Connection c = dataSource.getConnection()) {
            boolean valid = c.isValid(2);
            long ms = System.currentTimeMillis() - t0;
            out.put("ok", valid);
            out.put("latencyMs", ms);
            out.put("product", c.getMetaData().getDatabaseProductName() + " " + c.getMetaData().getDatabaseProductVersion());
            out.put("url", c.getMetaData().getURL());
        } catch (Exception e) {
            out.put("ok", false);
            out.put("latencyMs", System.currentTimeMillis() - t0);
            out.put("error", e.getMessage());
        }
        return out;
    }

    private Map<String, Object> probeRedis() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", false);
        out.put("latencyMs", -1);
        try {
            long t0 = System.currentTimeMillis();
            // 用 redis-cli 探测(Windows 友好,不依赖额外 client lib)
            ProcessBuilder pb = new ProcessBuilder("cmd", "/c", "redis-cli -h localhost -p 6379 PING");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String out1 = new java.util.Scanner(p.getInputStream(), "UTF-8").useDelimiter("\\A").hasNext() ? new java.util.Scanner(p.getInputStream(), "UTF-8").next().trim() : "";
            int rc = p.waitFor();
            long ms = System.currentTimeMillis() - t0;
            out.put("latencyMs", ms);
            out.put("ok", rc == 0 && "PONG".equalsIgnoreCase(out1));
            out.put("response", out1.isEmpty() ? ("exit=" + rc) : out1);
            out.put("addr", "localhost:6379");
        } catch (Exception e) {
            out.put("error", e.getMessage());
        }
        return out;
    }
}

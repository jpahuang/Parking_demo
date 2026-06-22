package com.parking.controller;

import com.parking.common.Result;
import com.parking.entity.OperationLog;
import com.parking.mapper.OperationLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/logs")
@RequiredArgsConstructor
public class OperationLogController {

    private final OperationLogMapper operationLogMapper;

    /**
     * GET /api/logs?level=info&userId=1&action=login&q=xxx&from=2024-01-01&to=2024-12-31&limit=50
     * Returns recent logs, ordered desc by created_at.
     */
    @GetMapping
    public Result<Map<String, Object>> list(@RequestParam(required = false) String level,
                                              @RequestParam(required = false) String action,
                                              @RequestParam(required = false) String q,
                                              @RequestParam(required = false) Long userId,
                                              @RequestParam(required = false) String from,
                                              @RequestParam(required = false) String to,
                                              @RequestParam(required = false, defaultValue = "100") Integer limit) {
        log.debug("GET /api/logs level={} action={} q={} userId={} from={} to={} limit={}", level, action, q, userId, from, to, limit);
        var qw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<OperationLog>();
        if (level != null && !level.isEmpty()) qw.eq("level", level);
        if (action != null && !action.isEmpty()) qw.eq("action", action);
        if (userId != null) qw.eq("user_id", userId);
        if (q != null && !q.isEmpty()) {
            qw.and(w -> w.like("detail", q).or().like("target_type", q).or().like("username", q));
        }
        if (from != null && !from.isEmpty()) qw.ge("created_at", from + " 00:00:00");
        if (to != null && !to.isEmpty()) qw.le("created_at", to + " 23:59:59");
        qw.orderByDesc("created_at").last("LIMIT " + Math.min(limit, 500));
        List<OperationLog> logs = operationLogMapper.selectList(qw);

        // KPI 统计 (应用同样过滤)
        long total = operationLogMapper.selectCount(qw.clone());
        var loginQw = qw.clone();
        loginQw.eq("action", "login");
        long logins = operationLogMapper.selectCount(loginQw);
        var warnQw = qw.clone();
        warnQw.eq("level", "warn");
        long warns = operationLogMapper.selectCount(warnQw);
        var errQw = qw.clone();
        errQw.eq("level", "error");
        long errors = operationLogMapper.selectCount(errQw);

        Map<String, Object> data = new HashMap<>();
        data.put("list", logs);
        Map<String, Object> kpi = new HashMap<>();
        kpi.put("total", total);
        kpi.put("logins", logins);
        kpi.put("warns", warns);
        kpi.put("errors", errors);
        data.put("kpi", kpi);
        return Result.ok(data);
    }

    @GetMapping("/{id}")
    public Result<OperationLog> getById(@PathVariable Long id) {
        OperationLog l = operationLogMapper.selectById(id);
        return l == null ? Result.fail(404, "Log not found") : Result.ok(l);
    }
}

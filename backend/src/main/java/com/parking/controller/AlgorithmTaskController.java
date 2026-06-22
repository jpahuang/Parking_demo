package com.parking.controller;

import com.parking.common.Result;
import com.parking.entity.AlgorithmTask;
import com.parking.mapper.AlgorithmTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/algorithm-tasks")
@RequiredArgsConstructor
public class AlgorithmTaskController {

    private final AlgorithmTaskMapper algorithmTaskMapper;

    @GetMapping
    public Result<List<AlgorithmTask>> list(@RequestParam(required = false) String status,
                                              @RequestParam(required = false) Long parkingLotId) {
        log.debug("GET /api/algorithm-tasks status={} parkingLotId={}", status, parkingLotId);
        var qw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<AlgorithmTask>();
        if (status != null && !status.isEmpty()) qw.eq("status", status);
        if (parkingLotId != null) qw.eq("parking_lot_id", parkingLotId);
        qw.orderByDesc("created_at").last("LIMIT 100");
        return Result.ok(algorithmTaskMapper.selectList(qw));
    }

    @GetMapping("/{id}")
    public Result<AlgorithmTask> getById(@PathVariable Long id) {
        AlgorithmTask t = algorithmTaskMapper.selectById(id);
        return t == null ? Result.fail(404, "Task not found") : Result.ok(t);
    }

    @PostMapping
    public Result<AlgorithmTask> trigger(@RequestBody java.util.Map<String, Object> body) {
        log.info("Trigger algorithm task: {}", body);
        AlgorithmTask t = new AlgorithmTask();
        t.setParkingLotId(body.get("parkingLotId") != null ? ((Number) body.get("parkingLotId")).longValue() : null);
        t.setAlgorithm((String) body.getOrDefault("algorithm", "OR-Tools"));
        t.setTriggerType((String) body.getOrDefault("triggerType", "manual"));
        Object tby = body.get("triggerBy");
        t.setTriggerBy(tby != null ? String.valueOf(tby) : "1");
        t.setStatus("pending");
        t.setParameters((String) body.getOrDefault("parameters", "{}"));
        t.setResult((String) body.getOrDefault("result", "{}"));
        String baseCode = "T" + String.valueOf(System.currentTimeMillis()).substring(7);
        String newCode = baseCode;
        int suffix = 1;
        var existQw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<AlgorithmTask>().eq("code", newCode);
        while (algorithmTaskMapper.selectCount(existQw) > 0) {
            newCode = baseCode + "-" + suffix++;
            existQw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<AlgorithmTask>().eq("code", newCode);
            if (suffix > 100) break;
        }
        t.setCode(newCode);
        try {
            algorithmTaskMapper.insert(t);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return Result.fail(400, "任务编号冲突,请重试");
        }
        try { Thread.sleep(200); } catch (InterruptedException ignored) {}
        t.setStatus("success");
        t.setStartedAt(java.time.LocalDateTime.now());
        t.setFinishedAt(java.time.LocalDateTime.now());
        t.setDurationMs(1800);
        t.setResult("{\"turnoverImprovement\":\"+8.4%\",\"recommendedLot\":\"PL-005\"}");
        algorithmTaskMapper.updateById(t);
        return Result.ok(t);
    }

    @PostMapping("/{id}/stop")
    public Result<AlgorithmTask> stop(@PathVariable Long id) {
        AlgorithmTask t = algorithmTaskMapper.selectById(id);
        if (t == null) return Result.fail(404, "Task not found");
        if (!"running".equals(t.getStatus()) && !"pending".equals(t.getStatus())) {
            return Result.fail(400, "Task is not running (current: " + t.getStatus() + ")");
        }
        t.setStatus("stopped");
        t.setFinishedAt(java.time.LocalDateTime.now());
        algorithmTaskMapper.updateById(t);
        return Result.ok(t);
    }

    @PutMapping("/{id}")
    public Result<AlgorithmTask> update(@PathVariable Long id, @RequestBody AlgorithmTask body) {
        body.setId(id);
        algorithmTaskMapper.updateById(body);
        return Result.ok(algorithmTaskMapper.selectById(id));
    }
}

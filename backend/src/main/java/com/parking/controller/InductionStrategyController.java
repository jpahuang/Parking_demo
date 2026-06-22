package com.parking.controller;

import com.parking.common.Result;
import com.parking.entity.InductionStrategy;
import com.parking.entity.ParkingLot;
import com.parking.mapper.InductionStrategyMapper;
import com.parking.mapper.ParkingLotMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/strategies")
@RequiredArgsConstructor
public class InductionStrategyController {

    private final InductionStrategyMapper strategyMapper;
    private final ParkingLotMapper parkingLotMapper;

    @GetMapping
    public Result<List<InductionStrategy>> list(@RequestParam(required = false) String type,
                                                  @RequestParam(required = false) Integer active) {
        log.debug("GET /api/strategies type={} active={}", type, active);
        var qw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<InductionStrategy>();
        if (type != null && !type.isEmpty()) qw.eq("type", type);
        if (active != null) qw.eq("active", active);
        qw.orderByAsc("code");
        List<InductionStrategy> list = strategyMapper.selectList(qw);
        list.forEach(p -> p.setName(fixEncoding(p.getName())));
        return Result.ok(list);
    }

    @GetMapping("/{id}")
    public Result<InductionStrategy> getById(@PathVariable Long id) {
        InductionStrategy p = strategyMapper.selectById(id);
        if (p == null) return Result.fail(404, "Strategy not found");
        p.setName(fixEncoding(p.getName()));
        return Result.ok(p);
    }

    @PostMapping
    public Result<InductionStrategy> create(@RequestBody InductionStrategy body) {
        body.setId(null);
        if (body.getCode() != null && !body.getCode().isEmpty()) {
            String baseCode = body.getCode();
            String newCode = baseCode;
            int suffix = 1;
            var existQw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<InductionStrategy>().eq("code", newCode);
            while (strategyMapper.selectCount(existQw) > 0) {
                newCode = baseCode + "-" + suffix;
                existQw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<InductionStrategy>().eq("code", newCode);
                suffix++;
                if (suffix > 100) return Result.fail(400, "Code 冲突次数过多,请换一个编号");
            }
            body.setCode(newCode);
        }
        try {
            strategyMapper.insert(body);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return Result.fail(400, "编号已存在,请换一个");
        }
        return Result.ok(body);
    }

    @PutMapping("/{id}")
    public Result<InductionStrategy> update(@PathVariable Long id, @RequestBody InductionStrategy body) {
        var uw = new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<InductionStrategy>();
        uw.eq("id", id);
        if (body.getName() != null) uw.set("name", body.getName());
        if (body.getType() != null) uw.set("type", body.getType());
        if (body.getMaxWalkM() != null) uw.set("max_walk_m", body.getMaxWalkM());
        if (body.getWeightConfig() != null) uw.set("weight_config", body.getWeightConfig());
        if (body.getTimeWindows() != null) uw.set("time_windows", body.getTimeWindows());
        if (body.getActive() != null) uw.set("active", body.getActive());
        if (body.getDescription() != null) uw.set("description", body.getDescription());
        strategyMapper.update(null, uw);
        InductionStrategy updated = strategyMapper.selectById(id);
        return Result.ok(updated);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        strategyMapper.deleteById(id);
        return Result.ok();
    }

    @PostMapping("/{id}/activate")
    public Result<InductionStrategy> activate(@PathVariable Long id, @RequestBody(required = false) java.util.Map<String, Object> body) {
        InductionStrategy p = strategyMapper.selectById(id);
        if (p == null) return Result.fail(404, "Strategy not found");
        Integer active = (body != null && body.get("active") != null) ? ((Number) body.get("active")).intValue() : 1;
        p.setActive(active);
        strategyMapper.updateById(p);
        return Result.ok(p);
    }

    /**
     * Apply strategy to parking lot(s).
     * Body: {parkingLotIds: [1,2,3], all: false, operator: "admin"}
     */
    @PostMapping("/{id}/apply")
    public Result<Map<String, Object>> apply(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        InductionStrategy p = strategyMapper.selectById(id);
        if (p == null) return Result.fail(404, "Strategy not found");
        if (body == null) return Result.fail(400, "Body required: {parkingLotIds|all, operator}");

        p.setActive(1);
        strategyMapper.updateById(p);

        java.util.List<Long> targets = new java.util.ArrayList<>();
        Object all = body.get("all");
        if (all instanceof Boolean && (Boolean) all) {
            var qw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ParkingLot>();
            qw.eq("status", "open");
            parkingLotMapper.selectList(qw).forEach(it -> targets.add(it.getId()));
        } else {
            Object raw = body.get("parkingLotIds");
            if (raw instanceof java.util.List<?> list) {
                for (Object o : list) {
                    if (o instanceof Number n) targets.add(n.longValue());
                }
            }
        }
        if (targets.isEmpty()) return Result.fail(400, "No target parking lot");

        int updated = 0;
        for (Long lid : targets) {
            ParkingLot lot = parkingLotMapper.selectById(lid);
            if (lot == null) continue;
            lot.setStrategyId(id);
            parkingLotMapper.updateById(lot);
            updated++;
        }
        return Result.ok(Map.of(
                "strategyId", id,
                "appliedCount", updated,
                "parkingLotIds", targets
        ));
    }

    private String fixEncoding(String s) {
        if (s == null) return null;
        try {
            byte[] bytes = s.getBytes("ISO-8859-1");
            String s2 = new String(bytes, "UTF-8");
            if (s2.replaceAll("[\\x00-\\x7F]", "").length() < s.replaceAll("[\\x00-\\x7F]", "").length()) {
                return s;
            }
            return s2;
        } catch (Exception e) { return s; }
    }
}

package com.parking.controller;

import com.parking.common.Result;
import com.parking.entity.ParkingLot;
import com.parking.entity.ParkingLotKpi;
import com.parking.entity.ParkingLotLiveState;
import com.parking.mapper.ParkingLotKpiMapper;
import com.parking.mapper.ParkingLotLiveStateMapper;
import com.parking.mapper.ParkingLotMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * ParkingLot CRUD + live state + KPI series.
 * Base path: /api/parking-lots
 */
@Slf4j
@RestController
@RequestMapping("/api/parking-lots")
@RequiredArgsConstructor
public class ParkingLotController {

    private final ParkingLotMapper parkingLotMapper;
    private final ParkingLotLiveStateMapper liveStateMapper;
    private final ParkingLotKpiMapper kpiMapper;

    @GetMapping
    public Result<List<ParkingLot>> list(@RequestParam(required = false) String status,
                                          @RequestParam(required = false) String district) {
        log.debug("GET /api/parking-lots status={} district={}", status, district);
        var qw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ParkingLot>();
        if (status != null && !status.isEmpty()) qw.eq("status", status);
        if (district != null && !district.isEmpty()) qw.eq("district", district);
        qw.orderByAsc("code");
        List<ParkingLot> list = parkingLotMapper.selectList(qw);
        list.forEach(p -> p.setName(fixEncoding(p.getName())));
        return Result.ok(list);
    }

    @GetMapping("/{id}")
    public Result<ParkingLot> getById(@PathVariable Long id) {
        ParkingLot p = parkingLotMapper.selectById(id);
        if (p == null) return Result.fail(404, "Parking lot not found");
        p.setName(fixEncoding(p.getName()));
        return Result.ok(p);
    }

    @PostMapping
    public Result<ParkingLot> create(@RequestBody ParkingLot body) {
        body.setId(null);
        if (body.getCode() != null && !body.getCode().isEmpty()) {
            String baseCode = body.getCode();
            String newCode = baseCode;
            int suffix = 1;
            var existQw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ParkingLot>().eq("code", newCode);
            while (parkingLotMapper.selectCount(existQw) > 0) {
                newCode = baseCode + "-" + suffix;
                existQw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ParkingLot>().eq("code", newCode);
                suffix++;
                if (suffix > 100) return Result.fail(400, "Code 冲突次数过多,请换一个编号");
            }
            body.setCode(newCode);
        }
        try {
            parkingLotMapper.insert(body);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return Result.fail(400, "编号已存在,请换一个");
        }
        body.setName(fixEncoding(body.getName()));
        return Result.ok(body);
    }

    @PutMapping("/{id}")
    public Result<ParkingLot> update(@PathVariable Long id, @RequestBody ParkingLot body) {
        body.setId(id);
        parkingLotMapper.updateById(body);
        ParkingLot updated = parkingLotMapper.selectById(id);
        return Result.ok(updated);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        parkingLotMapper.deleteById(id);
        return Result.ok();
    }

    /**
     * Live state of a parking lot.
     * GET /api/parking-lots/{id}/live
     */
    @GetMapping("/{id}/live")
    public Result<Map<String, Object>> live(@PathVariable Long id) {
        ParkingLot lot = parkingLotMapper.selectById(id);
        if (lot == null) return Result.fail(404, "Parking lot not found");
        lot.setName(fixEncoding(lot.getName()));

        ParkingLotLiveState s = liveStateMapper.selectById(id);
        Map<String, Object> resp = new HashMap<>();
        resp.put("parkingLot", lot);
        if (s != null) {
            resp.put("occupancyPct", s.getOccupancyPct());
            resp.put("availableSpaces", s.getAvailableSpaces());
            resp.put("entryVph", s.getEntryVph());
            resp.put("exitVph", s.getExitVph());
            resp.put("turnoverRate", s.getTurnoverRate());
            resp.put("waitingCount", s.getWaitingCount());
            resp.put("activeStrategy", s.getActiveStrategy());
            resp.put("wsLatencyMs", s.getWsLatencyMs());
            resp.put("updatedAt", s.getUpdatedAt());
        } else {
            resp.put("occupancyPct", 0);
            resp.put("availableSpaces", lot.getAvailableSpaces());
            resp.put("entryVph", 0);
            resp.put("exitVph", 0);
            resp.put("turnoverRate", 0);
            resp.put("waitingCount", 0);
            resp.put("activeStrategy", "greedy");
            resp.put("wsLatencyMs", 0);
        }
        return Result.ok(resp);
    }

    /**
     * Recent KPI series for ECharts.
     * GET /api/parking-lots/{id}/kpi?hours=24
     */
    @GetMapping("/{id}/kpi")
    public Result<List<ParkingLotKpi>> kpi(@PathVariable Long id,
                                             @RequestParam(defaultValue = "24") Integer hours) {
        if (hours < 1 || hours > 168) hours = 24;
        return Result.ok(kpiMapper.recent(id, hours));
    }

    /**
     * Switch parking lot induction strategy.
     * POST /api/parking-lots/{id}/strategy  body: {strategyCode: "greedy"|"balanced"|...}
     */
    @PostMapping("/{id}/strategy")
    public Result<Map<String, Object>> setStrategy(@PathVariable Long id, @RequestBody Map<String, String> body) {
        ParkingLotLiveState s = liveStateMapper.selectById(id);
        String code = body != null ? body.get("strategyCode") : null;
        if (code == null || code.isEmpty()) return Result.fail(400, "strategyCode required");
        if (s == null) {
            s = new ParkingLotLiveState();
            s.setParkingLotId(id);
            s.setAvailableSpaces(0);
            s.setOccupancyPct(0);
            s.setEntryVph(0);
            s.setExitVph(0);
            s.setTurnoverRate(java.math.BigDecimal.ZERO);
            s.setWaitingCount(0);
        }
        s.setActiveStrategy(code);
        if (liveStateMapper.selectById(id) == null) {
            liveStateMapper.insert(s);
        } else {
            liveStateMapper.updateById(s);
        }
        return Result.ok(Map.of("parkingLotId", id, "strategyCode", code));
    }

    /**
     * Heartbeat: random-walk occupancy and traffic for a parking lot.
     * POST /api/parking-lots/{id}/tick
     */
    @PostMapping("/{id}/tick")
    public Result<Map<String, Object>> tick(@PathVariable Long id) {
        ParkingLot lot = parkingLotMapper.selectById(id);
        if (lot == null) return Result.fail(404, "Parking lot not found");
        ParkingLotLiveState s = liveStateMapper.selectById(id);
        if (s == null) {
            s = new ParkingLotLiveState();
            s.setParkingLotId(id);
            s.setAvailableSpaces(lot.getAvailableSpaces() != null ? lot.getAvailableSpaces() : lot.getTotalSpaces());
            s.setOccupancyPct(50);
        }
        Random r = new Random();
        int delta = r.nextInt(11) - 5; // -5..+5
        int occ = Math.max(0, Math.min(100, (s.getOccupancyPct() != null ? s.getOccupancyPct() : 50) + delta));
        s.setOccupancyPct(occ);
        int total = lot.getTotalSpaces() != null ? lot.getTotalSpaces() : 100;
        s.setAvailableSpaces((int) Math.round(total * (100 - occ) / 100.0));
        s.setEntryVph(20 + r.nextInt(60));
        s.setExitVph(15 + r.nextInt(50));
        s.setTurnoverRate(java.math.BigDecimal.valueOf(2.0 + r.nextDouble() * 3.0));
        s.setWaitingCount(r.nextInt(8));
        s.setWsLatencyMs(20 + r.nextInt(60));
        s.setUpdatedAt(java.time.LocalDateTime.now());
        if (liveStateMapper.selectById(id) == null) {
            liveStateMapper.insert(s);
        } else {
            liveStateMapper.updateById(s);
        }
        lot.setAvailableSpaces(s.getAvailableSpaces());
        parkingLotMapper.updateById(lot);
        return Result.ok(Map.of(
                "occupancyPct", s.getOccupancyPct(),
                "availableSpaces", s.getAvailableSpaces(),
                "entryVph", s.getEntryVph(),
                "exitVph", s.getExitVph(),
                "turnoverRate", s.getTurnoverRate(),
                "waitingCount", s.getWaitingCount()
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

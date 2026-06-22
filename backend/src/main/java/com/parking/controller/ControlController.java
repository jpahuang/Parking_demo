package com.parking.controller;

import com.parking.common.Result;
import com.parking.entity.OperationLog;
import com.parking.mapper.OperationLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Manual control endpoints (lock lot / open lot / adjust rate).
 * Each action writes an operation_log row for audit.
 * NOTE: Real barrier / payment integration is mocked.
 */
@Slf4j
@RestController
@RequestMapping("/api/control")
@RequiredArgsConstructor
public class ControlController {

    private final OperationLogMapper operationLogMapper;

    /**
     * Lock or unlock a parking lot (close entry barrier).
     * Body: { parkingLotId, action ('lock'|'unlock'|'close'|'open'), operator, reason }
     */
    @PostMapping("/lot")
    public Result<Map<String, Object>> lotAction(@RequestBody Map<String, Object> body) {
        Long parkingLotId = body.get("parkingLotId") != null ? ((Number) body.get("parkingLotId")).longValue() : null;
        String action = (String) body.getOrDefault("action", "lock");
        String operator = (String) body.getOrDefault("operator", "system");
        String reason = (String) body.getOrDefault("reason", "");
        log.info("LOT ACTION: parkingLotId={}, action={}, operator={}, reason={}",
                parkingLotId, action, operator, reason);

        writeLog(operator, parkingLotId, "lot_" + action,
                "Parking lot " + action + " (reason: " + reason + ")", "info");

        Map<String, Object> data = new HashMap<>();
        data.put("parkingLotId", parkingLotId);
        data.put("action", action);
        data.put("ack", true);
        data.put("timestamp", System.currentTimeMillis());
        return Result.ok(data);
    }

    /**
     * Adjust hourly rate for a parking lot.
     * Body: { parkingLotId, newRate, operator, reason }
     */
    @PostMapping("/rate")
    public Result<Map<String, Object>> adjustRate(@RequestBody Map<String, Object> body) {
        Long parkingLotId = body.get("parkingLotId") != null ? ((Number) body.get("parkingLotId")).longValue() : null;
        java.math.BigDecimal newRate = body.get("newRate") != null
                ? new java.math.BigDecimal(String.valueOf(body.get("newRate")))
                : java.math.BigDecimal.ZERO;
        String operator = (String) body.getOrDefault("operator", "system");
        log.info("ADJUST RATE: parkingLotId={}, newRate={}, operator={}",
                parkingLotId, newRate, operator);

        writeLog(operator, parkingLotId, "adjust_rate",
                "Adjusted hourly rate to " + newRate, "info");

        Map<String, Object> data = new HashMap<>();
        data.put("parkingLotId", parkingLotId);
        data.put("newRate", newRate);
        data.put("ack", true);
        return Result.ok(data);
    }

    private void writeLog(String username, Long parkingLotId, String action, String detail, String level) {
        try {
            OperationLog l = new OperationLog();
            l.setUsername(username);
            l.setTargetType("parking_lot");
            l.setTargetId(parkingLotId);
            l.setAction(action);
            l.setDetail(detail);
            l.setLevel(level);
            l.setIpAddress("127.0.0.1");
            l.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(l);
        } catch (Exception e) {
            log.warn("write operation_log failed: {}", e.getMessage());
        }
    }
}

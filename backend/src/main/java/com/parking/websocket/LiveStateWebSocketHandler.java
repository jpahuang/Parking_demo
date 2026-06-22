package com.parking.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.parking.entity.ParkingLot;
import com.parking.entity.ParkingLotLiveState;
import com.parking.mapper.ParkingLotLiveStateMapper;
import com.parking.mapper.ParkingLotMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * WebSocket handler that broadcasts parking lot live state to all connected clients.
 *
 * - Clients connect to /ws/live
 * - Server pushes a JSON snapshot every 3 seconds for all parking lots
 * - Also exposes /tick to simulate state changes (via REST tick endpoint)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LiveStateWebSocketHandler extends TextWebSocketHandler {

    private final ParkingLotMapper parkingLotMapper;
    private final ParkingLotLiveStateMapper liveStateMapper;
    private final ObjectMapper om = new ObjectMapper();
    private final List<WebSocketSession> sessions = new CopyOnWriteArrayList<>();
    private final Random random = new Random();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
        log.info("WebSocket connected: {} (total={})", session.getId(), sessions.size());
        try { sendSnapshot(session); } catch (Exception e) { log.warn("initial snapshot failed: {}", e.getMessage()); }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        log.info("WebSocket closed: {} (total={})", session.getId(), sessions.size());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // Client can request a snapshot by sending "ping"
        String text = message.getPayload();
        if ("ping".equalsIgnoreCase(text) || "snapshot".equalsIgnoreCase(text)) {
            sendSnapshot(session);
        }
    }

    /**
     * Push a snapshot to all connected clients every 3 seconds.
     * For each parking lot, also drift its occupancy slightly to simulate real-time.
     */
    @Scheduled(fixedDelay = 3000)
    public void broadcastLoop() {
        if (sessions.isEmpty()) return;
        try {
            // Drift all live states
            List<ParkingLot> lots = parkingLotMapper.selectList(null);
            for (ParkingLot lot : lots) {
                driftState(lot);
            }
            // Broadcast
            for (WebSocketSession s : sessions) {
                try { sendSnapshot(s); } catch (Exception e) {
                    log.warn("push to {} failed: {}", s.getId(), e.getMessage());
                }
            }
        } catch (Exception e) {
            log.warn("broadcastLoop failed: {}", e.getMessage());
        }
    }

    private void sendSnapshot(WebSocketSession session) throws Exception {
        List<ParkingLot> lots = parkingLotMapper.selectList(null);
        List<Map<String, Object>> items = new java.util.ArrayList<>();
        for (ParkingLot lot : lots) {
            ParkingLotLiveState s = liveStateMapper.selectById(lot.getId());
            Map<String, Object> item = new HashMap<>();
            item.put("id", lot.getId());
            item.put("code", lot.getCode());
            item.put("name", lot.getName());
            item.put("status", lot.getStatus());
            item.put("totalSpaces", lot.getTotalSpaces());
            item.put("hourlyRate", lot.getHourlyRate());
            if (s != null) {
                item.put("occupancyPct", s.getOccupancyPct());
                item.put("availableSpaces", s.getAvailableSpaces());
                item.put("entryVph", s.getEntryVph());
                item.put("exitVph", s.getExitVph());
                item.put("turnoverRate", s.getTurnoverRate());
                item.put("waitingCount", s.getWaitingCount());
                item.put("activeStrategy", s.getActiveStrategy());
                item.put("wsLatencyMs", s.getWsLatencyMs());
                item.put("updatedAt", s.getUpdatedAt());
            }
            items.add(item);
        }
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("type", "snapshot");
        envelope.put("ts", System.currentTimeMillis());
        envelope.put("count", items.size());
        envelope.put("items", items);
        synchronized (session) {
            if (session.isOpen()) {
                session.sendMessage(new TextMessage(om.writeValueAsString(envelope)));
            }
        }
    }

    private void driftState(ParkingLot lot) {
        ParkingLotLiveState s = liveStateMapper.selectById(lot.getId());
        if (s == null) {
            s = new ParkingLotLiveState();
            s.setParkingLotId(lot.getId());
            s.setAvailableSpaces(lot.getAvailableSpaces() != null ? lot.getAvailableSpaces() : (lot.getTotalSpaces() != null ? lot.getTotalSpaces() : 100));
            s.setOccupancyPct(50);
            s.setEntryVph(30);
            s.setExitVph(25);
            s.setTurnoverRate(java.math.BigDecimal.valueOf(3.0));
            s.setWaitingCount(0);
            s.setActiveStrategy("greedy");
            s.setWsLatencyMs(30);
        }
        // Random walk: occupancy ±3
        int occ = Math.max(0, Math.min(100, s.getOccupancyPct() + (random.nextInt(7) - 3)));
        s.setOccupancyPct(occ);
        int total = lot.getTotalSpaces() != null ? lot.getTotalSpaces() : 100;
        s.setAvailableSpaces((int) Math.round(total * (100 - occ) / 100.0));
        s.setEntryVph(Math.max(0, s.getEntryVph() + (random.nextInt(11) - 5)));
        s.setExitVph(Math.max(0, s.getExitVph() + (random.nextInt(11) - 5)));
        s.setWaitingCount(Math.max(0, s.getWaitingCount() + (random.nextInt(3) - 1)));
        s.setWsLatencyMs(20 + random.nextInt(50));
        s.setUpdatedAt(java.time.LocalDateTime.now());
        if (liveStateMapper.selectById(lot.getId()) == null) {
            liveStateMapper.insert(s);
        } else {
            liveStateMapper.updateById(s);
        }
        // Sync back to parking_lot.availableSpaces
        lot.setAvailableSpaces(s.getAvailableSpaces());
        parkingLotMapper.updateById(lot);
    }
}

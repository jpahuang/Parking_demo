package com.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("p_parking_lot_live_state")
public class ParkingLotLiveState {
    @TableId(type = IdType.INPUT)
    private Long parkingLotId;

    /** 0-100 */
    @TableField("occupancy_pct")
    private Integer occupancyPct;

    /** spaces currently free */
    @TableField("available_spaces")
    private Integer availableSpaces;

    /** vehicles per hour entering */
    @TableField("entry_vph")
    private Integer entryVph;

    /** vehicles per hour exiting */
    @TableField("exit_vph")
    private Integer exitVph;

    /** turnover rate: cars per space per day */
    @TableField("turnover_rate")
    private BigDecimal turnoverRate;

    /** drivers waiting in queue */
    @TableField("waiting_count")
    private Integer waitingCount;

    /** currently active strategy code */
    @TableField("active_strategy")
    private String activeStrategy;

    /** WebSocket latency in ms */
    @TableField("ws_latency_ms")
    private Integer wsLatencyMs;

    private LocalDateTime updatedAt;
}

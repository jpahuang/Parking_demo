package com.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("p_parking_lot_kpi")
public class ParkingLotKpi {
    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("parking_lot_id")
    private Long parkingLotId;

    @TableField("ts")
    private LocalDateTime ts;

    /** 0-100 */
    @TableField("occupancy_pct")
    private BigDecimal occupancyPct;

    /** cars per space per day */
    @TableField("turnover_rate")
    private BigDecimal turnoverRate;

    /** average parking duration in minutes */
    @TableField("avg_park_min")
    private BigDecimal avgParkMin;

    /** how many times this lot was recommended by induction algorithm */
    @TableField("induction_count")
    private Integer inductionCount;

    /** driver-side wait time in seconds */
    @TableField("wait_s")
    private Integer waitS;
}

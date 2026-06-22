package com.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("p_parking_lot")
public class ParkingLot {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String name;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String address;
    private String district;

    /** total number of parking spaces */
    @TableField("total_spaces")
    private Integer totalSpaces;

    /** currently available parking spaces */
    @TableField("available_spaces")
    private Integer availableSpaces;

    /** hourly rate in CNY */
    @TableField("hourly_rate")
    private BigDecimal hourlyRate;

    /** indoor / outdoor / underground / rooftop */
    private String type;

    /** open / closed / maintenance */
    private String status;

    @TableField("strategy_id")
    private Long strategyId;

    /** 1=supports EV charging, 0=not */
    @TableField("has_ev_charging")
    private Integer hasEvCharging;

    private String description;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}

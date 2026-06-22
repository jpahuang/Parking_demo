package com.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("p_algorithm_task")
public class AlgorithmTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;

    @TableField("parking_lot_id")
    private Long parkingLotId;

    /** OR-Tools / GA / DQN */
    private String algorithm;

    /** manual / scheduled / occupancy / waiting */
    @TableField("trigger_type")
    private String triggerType;

    @TableField("trigger_by")
    private String triggerBy;

    /** JSON */
    private String parameters;

    /** JSON */
    private String result;

    @TableField("duration_ms")
    private Integer durationMs;

    /** pending / running / success / failed */
    private String status;

    @TableField("error_msg")
    private String errorMsg;

    @TableField("started_at")
    private LocalDateTime startedAt;

    @TableField("finished_at")
    private LocalDateTime finishedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;
}

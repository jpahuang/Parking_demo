package com.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("p_induction_strategy")
public class InductionStrategy {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String name;

    /** greedy / balanced / distance / ml / or-tools */
    private String type;

    /** max distance in meters a driver is willing to walk */
    @TableField("max_walk_m")
    private Integer maxWalkM;

    /** JSON string: ranking weights */
    @TableField("weight_config")
    private String weightConfig;

    /** JSON string: time windows when this strategy applies */
    @TableField("time_windows")
    private String timeWindows;

    /** 1=active, 0=inactive */
    private Integer active;

    private String description;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}

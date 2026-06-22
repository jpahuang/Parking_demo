package com.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("p_backup_record")
public class BackupRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;

    /** auto / manual */
    private String type;

    /** mysql / redis / full */
    private String target;

    private String path;

    @TableField("size_bytes")
    private Long sizeBytes;

    private String note;

    private String operator;

    /** success / failed */
    private String status;

    @TableField("error_message")
    private String errorMessage;

    @TableField("created_at")
    private LocalDateTime createdAt;
}

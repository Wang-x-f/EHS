package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("record_event")
public class RecordEvent {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long recordId;
    private String module;
    private String action;
    private String fromStatus;
    private String toStatus;
    private Long operatorId;
    private String operatorName;
    private String comment;
    private String extraJson;
    private LocalDateTime createTime;
}

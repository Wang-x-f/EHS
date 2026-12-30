package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 元数据驱动的业务记录统一载体。
 * tenant_id 强隔离；domain 特定字段存于 payload_json（JSON Schema 由 ModuleCatalog 下发）。
 */
@Data
@TableName("biz_record")
public class BizRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String module;
    private String code;
    private String title;
    private String status;
    private String level;
    private Long groupId;
    private String groupName;
    private String owner;
    private Long ownerId;
    private String area;
    private String location;
    private String source;
    private String tags;
    private String dueDate;
    private String completedAt;
    private Integer overdue;
    private String createdBy;
    private String createdByName;
    private String payloadJson;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}

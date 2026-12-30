package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_audit_log")
public class SysAuditLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long operatorId;
    private String operatorName;
    private String module;
    private String action;
    private String target;
    private String beforeJson;
    private String afterJson;
    private String entry;
    private String ip;
    private LocalDateTime createTime;
}

package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_todo")
public class SysTodo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String title;
    private String module;
    private Long recordId;
    private String type;
    private Long assigneeId;
    private String assigneeName;
    private String status;
    private String priority;
    private String dueDate;
    private LocalDateTime createTime;
    @TableLogic
    private Integer deleted;
}

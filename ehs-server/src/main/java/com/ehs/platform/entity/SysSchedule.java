package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_schedule")
public class SysSchedule {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String title;
    private String category;
    private String startAt;
    private String endAt;
    private String owner;
    private String status;
    private String remark;
    private LocalDateTime createTime;
    @TableLogic
    private Integer deleted;
}

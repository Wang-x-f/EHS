package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_message")
public class SysMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long userId;
    private String title;
    private String content;
    private String type;
    private String channel;
    private Integer readFlag;
    private String link;
    private LocalDateTime createTime;
    @TableLogic
    private Integer deleted;
    /** 关联单据是否已处理（非持久化字段，查询时按记录状态计算） */
    @TableField(exist = false)
    private Boolean handled;
}

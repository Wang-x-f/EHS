package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_org_group")
public class SysOrgGroup {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long parentId;
    private String name;
    private String color;
    private Integer sortNo;
    private String leaderName;
    private String menuCodes;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;
}

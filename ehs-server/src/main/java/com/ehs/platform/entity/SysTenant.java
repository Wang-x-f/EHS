package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_tenant")
public class SysTenant {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private String shortName;
    private String contact;
    private String phone;
    private String expireDate;
    private String status;
    private Integer quotaUsers;
    private Integer quotaStorageMb;
    private Integer quotaAiCredit;
    private String moduleCodes;
    private LocalDateTime createTime;
}

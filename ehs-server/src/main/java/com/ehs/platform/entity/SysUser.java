package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String username;
    private String password;
    private String realName;
    private String phone;
    private String idCard;
    private String roleCode;
    private Long groupId;
    private String groupName;
    private String position;
    private String status;
    private Integer activated;
    private Integer mustChangePwd;
    private LocalDateTime firstLoginAt;
    private LocalDateTime lastLoginAt;
    private Integer memberView;
    private LocalDateTime createTime;
    @TableLogic
    private Integer deleted;

    public String maskPhone() {
        if (phone == null || phone.length() < 7) return phone;
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
    public String maskIdCard() {
        if (idCard == null || idCard.length() < 10) return idCard;
        return idCard.substring(0, 4) + "**********" + idCard.substring(idCard.length() - 4);
    }
}

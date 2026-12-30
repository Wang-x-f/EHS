package com.ehs.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_export_job")
public class SysExportJob {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String module;
    private String fileName;
    private String format;
    private String status;
    private Integer progress;
    private Integer rowCount;
    private String params;
    private String fileUrl;
    private String createdBy;
    private LocalDateTime createTime;
    private LocalDateTime finishTime;
    private LocalDateTime expireTime;
}

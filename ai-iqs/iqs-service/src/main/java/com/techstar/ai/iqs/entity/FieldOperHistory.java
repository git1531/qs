package com.techstar.ai.iqs.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
@TableName("iqs_field_oper_history")
@Schema(title = "字段操作记录")
public class FieldOperHistory {

    @Schema(title = "会话ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(title = "会话ID")
    @TableField("sql_id")
    private String sqlId;

    @Schema(title = "字段标识")
    @TableField("column_code")
    private String columnCode;

    @Schema(title = "字段操作")
    @TableField("oper")
    private String oper;

    @Schema(title = "字段操作时间")
    @TableField("oper_time")
    private Date opertime;
    
}

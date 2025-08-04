package com.techstar.ai.iqs.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("iqs_query_history")
@Schema(title = "对话历史记录")
public class QueryHistory {

    @Schema(title = "对话主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    @Schema(title = "开始时间")
    @TableField("begin_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;
    
    @Schema(title = "完成时间")
    @TableField("end_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    @Schema(title = "问题")
    @TableField("question")
    private String question;
    
    @Schema(title = "回答")
    @TableField("answer")
    private String answer;
    
    @Schema(title = "会话ID")
    @TableField("chat_id")
    private String chatId;
    
    @Schema(title = "sql")
    @TableField("sql_")
    private String sql;
    
    @Schema(title = "标题")
    @TableField("title_")
    private String title;
    
    @Schema(title = "数据源ID")
    @TableField("data_source_id")
    private String dataSourceId;
    
    @Schema(title = "类型,1为表格，2为推图")
    @TableField("type_")
    private String type;
    
    @Schema(title = "是否聚合查询")
    @TableField("agg")
    private String agg;
    
    @Schema(title = "字段信息")
    @TableField("fields")
    private String fields;
    
    @Schema(title = "是否智能体查询")
    @TableField("agent")
    private String agent;
    
    @Schema(title = "推理过程")
    @TableField("process_")
    private String process;
    
    @Schema(title = "结果状态码")
    @TableField("code")
    private Integer code;

    @Schema(title = "统计回答")
    @TableField("aggregate_answer")
    private String aggregateAnswer;
    
}
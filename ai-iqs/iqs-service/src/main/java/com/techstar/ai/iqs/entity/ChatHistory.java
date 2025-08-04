package com.techstar.ai.iqs.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("iqs_chat_history")
@Schema(title = "会话历史记录")
public class ChatHistory {
	
	@Schema(title = "会话主键")
	@TableId(value = "id", type = IdType.ASSIGN_UUID)
    private String id;

    @Schema(title = "开始时间")
    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @Schema(title = "名称")
    @TableField("name")
    private String name;
    
    @Schema(title = "用户ID")
    @TableField(value = "user_id")
    private Long userId;
    
}

package com.techstar.ai.iqs.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * @author zhh
 * @create 2025-06-19
 */
@Data
@TableName("iqs_data_history")
public class DataHistory {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("name")
    private String name;

    @TableField("sql_id")
    private String sqlId;

    @TableField("chat_id")
    private String chatId;

    @TableField("store_path")
    private String storePath;

    @TableField("finished")
    private Boolean finished;

    @TableField("is_success")
    private Boolean isSuccess;

    @TableField("create_date")
    private Date createDate;

    @TableField("update_date")
    private Date updateDate;

    @TableField("file_size")
    private Long fileSize;

    @TableField("generate_rate")
    private Integer generateRate;
    
    @TableField("user_id")
    private Long userId;
}

package com.techstar.ai.iqs.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * @author lilei
 * @create 2025-06-17-2025/6/17
 */
@Data
@TableName("iqs_db_table_info")
public class IqsDbTableInfo {
    //CREATE TABLE `iqs_db_table_info` (
    //  `id` bigint NOT NULL COMMENT '主键ID',
    //  `db_id` bigint DEFAULT NULL COMMENT '所属数据库ID',
    //  `name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '表名',
    //  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '表描述',
    //  `frontend_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '前端描述（供前端编辑或展示）',
    //  `llm_desc` text COMMENT '大模型推理描述',
    //  `alias` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '表别名（用于前端展示）',
    //  `graph_info` text COMMENT '前端图信息',
    //  `ext_info` text COMMENT '拓展字段',
    //  `record_info` longtext COMMENT '缓存数据信息',
    //  `heat` int DEFAULT '0',
    //  `in_graph_state` int DEFAULT NULL COMMENT '1:在数字视图中  else:通过外键判断是否在视图中',
    //  PRIMARY KEY (`id`) USING BTREE,
    //  UNIQUE KEY `uq_dbid_name` (`db_id`,`name`)
    //) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据库中表的信息';

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 所属数据库ID
     */
    private Long dbId;

    /**
     * 表名
     */
    private String name;

    /**
     * 表描述
     */
    private String description;

    /**
     * 前端描述（供前端编辑或展示）
     */
    private String frontendDesc;

    /**
     * 大模型推理描述
     */
    private String llmDesc;

    /**
     * 表别名（用于前端展示）
     */
    private String alias;

    /**
     * 前端图信息
     */
    private String graphInfo;

    /**
     * 拓展字段
     */
    private String extInfo;

    /**
     * 缓存数据信息
     */
    private String recordInfo;

    /**
     * 热度
     */
    private Integer heat;

    /**
     * 在数字视图中的状态
     * 1:在数字视图中
     * else:通过外键判断是否在视图中
     */
    private Integer inGraphState;

    @TableField(exist = false)
    private List<IqsDbColumnInfo> columns = new ArrayList<>();

    @TableField(exist = false)
    private List<IqsDbForeignKeyInfo> foreignKeys = new ArrayList<>();

    public String getShowDesc() {
        //优先级 1:description 2:frontendDesc 3:llmDesc
        return description == null ? (frontendDesc == null ? llmDesc : frontendDesc) : description;
    }

}

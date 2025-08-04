package com.techstar.ai.iqs.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @author lilei
 * @create 2025-06-17-2025/6/17
 */
@Data
@TableName("iqs_db_foreign_key_info")
public class IqsDbForeignKeyInfo {
    //CREATE TABLE `iqs_db_foreign_key_info` (
    //  `id` bigint NOT NULL COMMENT '主键ID',
    //  `constraint_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '外键约束名称',
    //  `table_id` bigint DEFAULT NULL COMMENT '当前表ID',
    //  `table_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '当前表名称',
    //  `column_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '当前表的外键字段名',
    //  `ref_schema_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '引用表所在的数据库/Schema',
    //  `ref_table_id` bigint DEFAULT NULL COMMENT '引用的表id',
    //  `ref_table_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '引用的表名',
    //  `ref_column_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '引用表的字段名',
    //  `line_style` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '连线样式，solid=实线，dashed=虚线',
    //  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '外键说明（可选）',
    //  `frontend_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '前端描述（供前端编辑或展示）',
    //  `llm_desc` text COMMENT '大模型推理描述',
    //  `fk_source_type` int DEFAULT NULL COMMENT '1:数据源原生schema  2:用户编辑添加  3:llm推理外键',
    //  PRIMARY KEY (`id`) USING BTREE
    //) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据库表外键信息';
    /**
     * 主键ID
     */
    private Long id;

    /**
     * 外键约束名称
     */
    private String constraintName;

    /**
     * 当前表ID
     */
    private Long tableId;

    /**
     * 当前表名称
     */
    private String tableName;

    /**
     * 当前表的外键字段名
     */
    private String columnName;

    /**
     * 引用表所在的数据库/Schema
     */
    private String refSchemaName;

    /**
     * 引用的表ID
     */
    private Long refTableId;

    /**
     * 引用的表名
     */
    private String refTableName;

    /**
     * 引用表的字段名
     */
    private String refColumnName;

    /**
     * 外键说明（可选）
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
     * 连线样式：solid=实线，dashed=虚线（前端用）
     */
    private String lineStyle;

    /**
     * 外键来源类型：1=数据源原生schema 2=用户编辑添加 3=llm推理外键
     */
    private Integer fkSourceType;

    public String getShowDesc() {
        //优先级 1:description 2:frontendDesc 3:llmDesc
        return description == null ? (frontendDesc == null ? llmDesc : frontendDesc) : description;
    }
}

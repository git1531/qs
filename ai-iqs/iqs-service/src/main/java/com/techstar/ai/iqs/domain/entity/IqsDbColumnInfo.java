package com.techstar.ai.iqs.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @author lilei
 * @create 2025-06-17-2025/6/17
 */
@Data
@TableName("iqs_db_column_info")
public class IqsDbColumnInfo {
    //CREATE TABLE `iqs_db_column_info` (
    //  `id` bigint NOT NULL COMMENT '主键ID',
    //  `table_id` bigint DEFAULT NULL COMMENT '所属表ID',
    //  `table_name` varchar(255) DEFAULT NULL COMMENT '所属表名称',
    //  `name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '字段名称',
    //  `data_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '字段类型（如 VARCHAR、INT 等）',
    //  `length` bigint DEFAULT NULL COMMENT '字段长度',
    //  `numeric_precision` int DEFAULT NULL COMMENT '字段精度（仅数值类型有效）',
    //  `idx` int DEFAULT NULL COMMENT '字段顺序',
    //  `primary_key_flag` int DEFAULT '0' COMMENT '主键标记：0=否，1=是',
    //  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '字段描述',
    //  `frontend_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '字段前端描述（供前端编辑或展示）',
    //  `llm_desc` text COMMENT '大模型推理描述',
    //  PRIMARY KEY (`id`) USING BTREE
    //) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据库表字段信息';

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 所属表ID
     */
    private Long tableId;

    /**
     * 所属表名称
     */
    private String tableName;

    /**
     * 字段名称
     */
    private String name;

    /**
     * 字段类型（如 VARCHAR、INT 等）
     */
    private String dataType;

    /**
     * 字段长度
     */
    private Long length;

    /**
     * 字段精度（仅数值类型有效）
     */
    private Integer numericPrecision;

    /**
     * 字段顺序
     */
    private Integer idx;

    /**
     * 主键标记：0=否，1=是
     */
    private Integer primaryKeyFlag;

    /**
     * 字段描述
     */
    private String description;

    /**
     * 字段前端描述（供前端编辑或展示）
     */
    private String frontendDesc;

    /**
     * 大模型推理描述
     */
    private String llmDesc;

    public String getShowDesc() {
        //优先级 1:description 2:frontendDesc 3:llmDesc
        return description == null ? (frontendDesc == null ? llmDesc : frontendDesc) : description;
    }

}

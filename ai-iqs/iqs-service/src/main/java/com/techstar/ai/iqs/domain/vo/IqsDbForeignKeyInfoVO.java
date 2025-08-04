package com.techstar.ai.iqs.domain.vo;

import lombok.Data;

/**
 * @author lilei
 * @create 2025-06-18-2025/6/18
 */
@Data
public class IqsDbForeignKeyInfoVO {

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

}

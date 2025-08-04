package com.techstar.ai.iqs.domain.vo;

import lombok.Data;

/**
 * @author lilei
 * @create 2025-06-18-2025/6/18
 */
@Data
public class IqsDbColumnInfoVO {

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
}

package com.techstar.ai.iqs.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * @author lilei
 * @create 2025-06-18-2025/6/18
 */
@Data
public class IqsDbTableInfoVO {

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

    private List<IqsDbColumnInfoVO> fields;
//    /**
//     * 密度
//     */
//    private int density;
    /**
     * 体积
     */
    private int volume;
    /**
     * 热度
     */
    private int heat;

}

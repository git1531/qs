package com.techstar.ai.iqs.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @author lilei
 * @create 2025-07-29-2025/7/29
 */
@Data
@TableName("iqs_db_graph_version_history_record")
public class IqsDbGraphVersionHistoryRecord {
    //CREATE TABLE `iqs_db_graph_version_history_record` (
    //  `id` bigint NOT NULL COMMENT '主键id',
    //  `version_history_id` bigint NOT NULL COMMENT '关联的结构版本ID',
    //  `order_idx` int NOT NULL COMMENT '记录排序',
    //  `type_code` int NOT NULL COMMENT '1:表改动  2:字段改动  3:外键改动',
    //  `sub_type_code` int NOT NULL COMMENT '1/1-表新增,1/2-表删除,1/3-表描述修改,1/4-表位置修改\n                                \r\n2/3-字段描述修改\n                                \r\n3/1-外键新增,3/2-外键删除,3/3-外键描述修改',
    //  `content` varchar(1024) COLLATE utf8mb4_general_ci NOT NULL COMMENT '变更内容描述',
    //  `table_name` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '表名称',
    //  `field_name` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '字段名称',
    //  `fk_table_name` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '外键所属表名称',
    //  `fk_field_name` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '外键所属字段名称',
    //  `fk_ref_table_name` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '外键引用表名称',
    //  `fk_ref_field_name` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '外键引用字段名称',
    //  PRIMARY KEY (`id`),
    //  KEY `idx_version_history_id` (`version_history_id`,`type_code`,`sub_type_code`) USING BTREE
    //) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

    /**
     * 主键id
     */
    private Long id;

    /**
     * 关联的结构版本ID
     */
    private Long versionHistoryId;

    /**
     * 记录排序
     */
    private Integer orderIdx;

    /**
     * 记录类型代码
     * 1:表改动
     * 2:字段改动
     * 3:外键改动
     */
    private Integer typeCode;

    /**
     * 子类型代码
     * 1/1-表新增
     * 1/2-表删除
     * 1/3-表描述修改
     * 1/4-表位置修改
     * 2/3-字段描述修改
     * 3/1-外键新增
     * 3/2-外键删除
     * 3/3-外键描述修改
     */
    private Integer subTypeCode;

    /**
     * 变更内容描述
     */
    private String content;

    /**
     * 表名称
     */
    private String tableName;

    /**
     * 字段名称
     */
    private String fieldName;

    /**
     * 外键所属表名称
     */
    private String fkTableName;

    /**
     * 外键所属字段名称
     */
    private String fkFieldName;

    /**
     * 外键引用表名称
     */
    private String fkRefTableName;

    /**
     * 外键引用字段名称
     */
    private String fkRefFieldName;
}

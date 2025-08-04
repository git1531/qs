package com.techstar.ai.iqs.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @author lilei
 * @create 2025-07-29-2025/7/29
 */
@Data
@TableName("iqs_db_graph_version_history")
public class IqsDbGraphVersionHistory {
    //CREATE TABLE `iqs_db_graph_version_history` (
    //  `id` bigint NOT NULL COMMENT '主键ID',
    //  `db_id` bigint NOT NULL COMMENT '数据源ID',
    //  `version` int NOT NULL COMMENT '版本号',
    //  `change_source` int NOT NULL COMMENT '1:同步  2:修改后保存',
    //  `create_time` datetime NOT NULL COMMENT '创建时间',
    //  `user_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '操作人',
    //  `user_name` varchar(255) DEFAULT NULL COMMENT '操作人名称',
    //  `full_graph_json` longtext COMMENT '完整数据库结构快照（JSON形式）',
    //  PRIMARY KEY (`id`),
    //  UNIQUE KEY `uk_dbid_version` (`db_id`,`version`)
    //) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据库结构版本历史表';

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 数据源ID
     */
    private Long dbId;

    /**
     * 版本号
     */
    private Integer version;

    /**
     * 变更来源
     * 1:同步
     * 2:修改后保存
     */
    private Integer changeSource;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 操作人
     */
    private Long userId;

    /**
     * 操作人名称
     */
    private String userName;

    /**
     * 完整数据库结构快照（JSON形式）
     */
    private String fullGraphJson;


}

package com.techstar.ai.iqs.domain.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * @author lilei
 * @create 2025-06-18-2025/6/18
 */
@Data
public class IqsDbLogs {
    //CREATE TABLE `iqs_db_logs` (
    //  `id` bigint NOT NULL,
    //  `db_id` bigint NOT NULL COMMENT '数据库id',
    //  `info` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '日志信息',
    //  `stage` int DEFAULT NULL COMMENT '当前进度',
    //  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    //  PRIMARY KEY (`id`)
    //) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

    /**
     * 日志ID
     */
    private Long id;

    /**
     * 数据库ID
     */
    private Long dbId;

    /**
     * 日志信息
     */
    private String info;

    /**
     * 当前进度
     */
    private Integer stage;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}

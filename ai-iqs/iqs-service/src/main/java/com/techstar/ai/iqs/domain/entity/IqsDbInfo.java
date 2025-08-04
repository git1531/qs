package com.techstar.ai.iqs.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.techstar.itmg.dtk.extend.license.utils.md5.Md5Utils;
import lombok.Data;

/**
 * @author lilei
 * @create 2025-06-17-2025/6/17
 */
@Data
@TableName("iqs_db_info")
public class IqsDbInfo {
    //CREATE TABLE `iqs_db_info` (
    //  `id` bigint NOT NULL COMMENT '主键ID',
    //  `data_source_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据源ID',
    //  `name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据库名称',
    //  `url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据库连接地址',
    //  `username` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据库用户名',
    //  `password` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据库密码',
    //  `ds_name` varchar(255) DEFAULT NULL COMMENT '数据量连接名称',
    //  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '数据库描述信息',
    //  `buss_type` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '业务类型',
    //  `db_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '数据库类型，例如 MYSQL、POSTGRES 等',
    //  `build_status` int DEFAULT '0' COMMENT '构建状态：1=构建中 2构建完成',
    //  `user_id` bigint DEFAULT NULL COMMENT '所属用户id',
    //  `prompt_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci COMMENT '数据库描述提示词',
    //  PRIMARY KEY (`id`) USING BTREE,
    //  UNIQUE KEY `uq_user_ds` (`user_id`,`data_source_id`)
    //) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据库信息表';

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 数据源ID
     */
    private String dataSourceId;

    /**
     * 数据库名称
     */
    private String name;

    /**
     * 数据库连接地址
     */
    private String url;

    /**
     * 数据库用户名
     */
    private String username;

    /**
     * 数据库密码
     */
    private String password;

    /**
     * 数据源连接名称
     */
    private String dsName;

    /**
     * 数据库描述信息
     */
    private String description;

    /**
     * 业务类型
     */
    private String bussType;

    /**
     * 数据库类型，例如 MYSQL、POSTGRES 等
     */
    private String dbType;

    /**
     * 构建状态：0=未构建 1=构建中 2构建完成
     */
    private Integer buildStatus;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 数据库描述提示词
     */
    private String promptDesc;


    public String md5() {
        return Md5Utils.generateCommonMD5( "IqsDbInfo{" +
                "dataSourceId='" + dataSourceId + '\'' +
                ", url='" + url + '\'' +
                ", username='" + username + '\'' +
                ", password='" + password + '\'' +
                ", dbType='" + dbType + '\'' +
                '}');
    }
}

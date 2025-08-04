package com.techstar.ai.iqs.domain.vo;

import lombok.Data;

/**
 * @author lilei
 * @create 2025-07-14-2025/7/14
 */
@Data
public class SimpleIqsDbInfoVO {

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
     * 主机地址
     * 1
     */
    private String hostUrl;

    /**
     * 数据库用户名
     */
    private String username;

    /**
     * 数据库密码
     */
    private String password;

    /**
     * 数据库描述信息
     */
    private String description;

    /**
     * 数据库描述信息
     * 1
     */
    private String dataSourceName;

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

}

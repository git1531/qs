package com.techstar.ai.iqs.domain.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * @author lilei
 * @create 2025-06-18-2025/6/18
 */
@Data
public class IqsDbInfoVO {

    /**
     * 数据源ID
     */
    private String dataSourceId;

    /**
     * 数据库名称
     */
    private String name;

    //      "version":15,
    //      "user_name":"张三",
    //      "version_create_time":"2025-07-29 15:08:36",
    /**
     * 版本号
     */
    private Integer version;

    /**
     * 创建人
     */
    private String userName;

    /**
     * 版本创建时间
     */
    private String versionCreateTime;

    /**
     * 是否是最新版本
     */
    private Boolean latestVersion;

    private List<IqsDbTableInfoVO> freeTableList = new ArrayList<>();

    private List<IqsDbTableInfoVO> useTableList = new ArrayList<>();

    private List<IqsDbForeignKeyInfoVO> relationList = new ArrayList<>();

}

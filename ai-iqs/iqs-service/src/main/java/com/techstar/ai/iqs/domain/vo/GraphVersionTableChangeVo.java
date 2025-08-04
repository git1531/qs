package com.techstar.ai.iqs.domain.vo;

import lombok.Data;

/**
 * @author lilei
 * @create 2025-07-30-2025/7/30
 */
@Data
public class GraphVersionTableChangeVo {
    //          "changeType":"1",		#1表新增  #2表删除  3:表修改
    //          "tableName":"aa"

    private Integer changeType;

    private String tableName;

}

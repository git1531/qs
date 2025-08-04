package com.techstar.ai.iqs.domain.vo;

import lombok.Data;

/**
 * @author lilei
 * @create 2025-07-30-2025/7/30
 */
@Data
public class GraphVersionFkChangeVo {
    //          "changeType":"1",		#1外键新增  #2外键删除  3:外键修改
    //          "fkTableName":"a",
    //          "fkFieldName":"a1",
    //          "fkRefTableName":"b",
    //          "fkRefFieldName":"b1"
    private Integer changeType;

    private String fkTableName;

    private String fkFieldName;

    private String fkRefTableName;

    private String fkRefFieldName;
}

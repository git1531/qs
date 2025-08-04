package com.techstar.ai.iqs.domain.dto;

import lombok.Data;

/**
 * @author lilei
 * @create 2025-07-30-2025/7/30
 */
@Data
public class GraphVersionCompareDto {

    //{
    //  "dataSourceId":"11",
    //  "newVersion": 15,  #新版本号
    //  "oldVersion": 14  #新版本号
    //}
    private String dataSourceId;

    private Integer newVersion;

    private Integer oldVersion;

}

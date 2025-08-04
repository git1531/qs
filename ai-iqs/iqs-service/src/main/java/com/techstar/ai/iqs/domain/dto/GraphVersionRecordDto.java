package com.techstar.ai.iqs.domain.dto;

import lombok.Data;

/**
 * @author lilei
 * @create 2025-07-29-2025/7/29
 */
@Data
public class GraphVersionRecordDto {

    //{
    //    "dataSourceId":"11",
    //    "version": 15,  #版本号
    //    "enablePage": true  #true时生效, 空或者false不生效
    //  }
    /**
     * 数据源ID
     */
    private String dataSourceId;

    /**
     * 版本号
     */
    private Integer version;

    /**
     * 是否启用分页
     */
    private Boolean enablePage = false; // 默认不启用分页，如果需要分页查询则设置为true

}

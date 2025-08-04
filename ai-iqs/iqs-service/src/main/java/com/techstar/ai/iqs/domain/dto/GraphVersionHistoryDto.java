package com.techstar.ai.iqs.domain.dto;

import lombok.Data;

/**
 * @author lilei
 * @create 2025-07-29-2025/7/29
 */
@Data
public class GraphVersionHistoryDto {

    //{
    //  "dataSourceId":"11",
    //  "keyword": "student_name"
    //}

    /**
     * 数据源ID
     */
    private String dataSourceId;

    /**
     * 关键字，用于模糊查询版本历史记录
     */
    private String keyword;

}

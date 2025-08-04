package com.techstar.ai.iqs.domain.vo;

import com.techstar.ai.iqs.domain.entity.IqsDbLogs;
import lombok.Data;

import java.util.List;

/**
 * @author lilei
 * @create 2025-06-18-2025/6/18
 */
@Data
public class DBLogsVO {

    //{
    //      "total":100,
    //      "current":10,
    //      "logList":[
    //        "id":"aab",
    //        "info":"正在初始化..."
    //      ]
    //    }

    /**
     * 日志总数
     */
    private Long total;

    /**
     * 当前页数
     */
    private Long current;

    /**
     * 日志列表
     */
    private List<IqsDbLogs> logList;

}

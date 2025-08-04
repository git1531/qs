package com.techstar.ai.iqs.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class ChartRecommendDTO {

	//question
    private String question;
    //数据查询的answer
    private String answer;
    //数据源title
    private String title;
    //会话ID
    private String chatId;
    //sqlId
    private String sqlId;
    //字段列表
    private List<String> columns;
    //字段操作记录列表
    private String fieldOper;
    //数据源ID
    private String dataSourceId;
    //sql
    private String sql;
}

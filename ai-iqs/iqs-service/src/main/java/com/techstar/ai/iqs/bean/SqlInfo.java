package com.techstar.ai.iqs.bean;

import java.time.LocalDateTime;
import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SqlInfo {
	
	//ID
    private String id;
    //数据查询的sql
    private String sql;
    //数据源id
    private String dataSourceId;
    //创建时间
    private LocalDateTime createTime;
    //会话ID
    private String chatId;
    //SQL标题
    private String title;
    //字段信息
    private String fields;
    
}

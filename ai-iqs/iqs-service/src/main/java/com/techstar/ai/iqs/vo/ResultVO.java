package com.techstar.ai.iqs.vo;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class ResultVO {
	
	private int code = 0;
	//sqlId,唯一
	private String sqlId;
	//sql
	private String sql;
	//会话ID
	private String chatId;
	//表格标题
	private String title;
	//是否聚合
	private String agg;
	//字段信息
	private String fields;
	
}

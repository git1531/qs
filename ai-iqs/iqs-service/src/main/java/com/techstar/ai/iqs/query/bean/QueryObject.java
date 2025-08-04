package com.techstar.ai.iqs.query.bean;

import com.techstar.ai.iqs.bean.Operation;

import lombok.Getter;
import lombok.Setter;

/**
 * 问数问题对象
 */
@Setter
@Getter
public class QueryObject {
	
	private String chatId;
	
	private String question;
	
	private String dataSourceId;
	
	private Operation operation;
	
}

package com.techstar.ai.iqs.bean;

public enum OperationEnum {

	count("count", "计数"), sum("sum", "求和"), avg("avg", "平均值"), max("max", "最大值"), min("min", "最小值"),
	desc("desc", "倒序排列"), asc("asc", "倒序排列"), ref("ref", "引用");

	private String code;
	private String description;

	OperationEnum() {
	}

	OperationEnum(String code, String description) {
		this.code = code;
		this.description = description;
	}

	public String getCode() {
		return code;
	}

	public String getDescription() {
		return description;
	}
	
	 // 新增静态方法通过code获取枚举实例
    public static OperationEnum fromCode(String code) {
        for (OperationEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }

}

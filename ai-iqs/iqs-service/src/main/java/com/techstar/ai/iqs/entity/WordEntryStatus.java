package com.techstar.ai.iqs.entity;

import lombok.Getter;

public enum WordEntryStatus {

    ENABLED("已启用", 1), DISABLED("已禁用", 0);

    @Getter
    private String name;
    @Getter
    private Integer code;

    WordEntryStatus(String name, Integer code) {
        this.name = name;
        this.code = code;
    }
}

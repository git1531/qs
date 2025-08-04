package com.techstar.ai.iqs.dto;

import lombok.Data;

@Data
public class WordEntryQuery {

    /**
     * 词条名称或标签
     */
    private String keyword;

    /**
     * 词条状态
     */
    private String status;

    /**
     * 用户id
     */
    private Long userId;
}

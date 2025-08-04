package com.techstar.ai.iqs.entity;

import com.baomidou.mybatisplus.annotation.*;

import java.util.Date;
import java.util.List;

import lombok.Data;

/**
 * @TableName iqs_word_entry
 */
@TableName(value = "iqs_word_entry")
@Data
public class WordEntry {
    /**
     *
     */
    @TableId
    private Long id;

    /**
     * 名称
     */
    private String name;

    /**
     * 知识库id
     */
    private String knowlegeBaseId;

    /**
     * 所属用户id
     */
    private Long userId;

    /**
     * 状态
     */
    private String status;

    /**
     * 创建人id
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createdDate;

    /**
     * 修改人
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long lastModifiedBy;

    /**
     * 修改时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date lastModifiedDate;

    @TableField(exist = false)
    private List<EntryTag> tags;

    @TableField(exist = false)
    private List<EntryRule> rules;

    @TableField(exist = false)
    private String tagNames;
}
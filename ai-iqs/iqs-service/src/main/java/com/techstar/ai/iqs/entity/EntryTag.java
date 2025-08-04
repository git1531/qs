package com.techstar.ai.iqs.entity;

import com.baomidou.mybatisplus.annotation.*;

import java.util.Date;
import lombok.Data;

/**
 * 
 * @TableName iqs_entry_tag
 */
@TableName(value ="iqs_entry_tag")
@Data
public class EntryTag {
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
     * 词条id
     */
    private Long entryId;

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
}
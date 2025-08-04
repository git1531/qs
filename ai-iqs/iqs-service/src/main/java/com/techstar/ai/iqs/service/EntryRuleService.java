package com.techstar.ai.iqs.service;

import com.techstar.ai.iqs.entity.EntryRule;
import com.baomidou.mybatisplus.extension.service.IService;

/**
* @author Chris Jiang
* @description 针对表【iqs_entry_rule】的数据库操作Service
* @createDate 2025-06-18 14:04:35
*/
public interface EntryRuleService extends IService<EntryRule> {

    void removeByWordEntryId(Long entryId);
}

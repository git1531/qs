package com.techstar.ai.iqs.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.techstar.ai.iqs.entity.EntryRule;
import com.techstar.ai.iqs.service.EntryRuleService;
import com.techstar.ai.iqs.mapper.EntryRuleMapper;
import org.springframework.stereotype.Service;

/**
 * @author Chris Jiang
 * @description 针对表【iqs_entry_rule】的数据库操作Service实现
 * @createDate 2025-06-18 14:04:35
 */
@Service
public class EntryRuleServiceImpl extends ServiceImpl<EntryRuleMapper, EntryRule>
        implements EntryRuleService {

    @Override
    public void removeByWordEntryId(Long entryId) {
        this.remove(Wrappers.lambdaQuery(EntryRule.class).eq(EntryRule::getEntryId, entryId));
    }
}





package com.techstar.ai.iqs.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.techstar.ai.iqs.entity.EntryTag;
import com.techstar.ai.iqs.service.EntryTagService;
import com.techstar.ai.iqs.mapper.EntryTagMapper;
import org.springframework.stereotype.Service;

/**
* @author Chris Jiang
* @description 针对表【iqs_entry_tag】的数据库操作Service实现
* @createDate 2025-06-18 14:00:38
*/
@Service
public class EntryTagServiceImpl extends ServiceImpl<EntryTagMapper, EntryTag>
    implements EntryTagService{

    @Override
    public void removeByWordEntryId(Long entryId) {
        this.remove(Wrappers.lambdaQuery(EntryTag.class).eq(EntryTag::getEntryId, entryId));
    }
}





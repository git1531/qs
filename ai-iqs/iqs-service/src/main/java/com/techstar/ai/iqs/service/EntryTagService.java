package com.techstar.ai.iqs.service;

import com.techstar.ai.iqs.entity.EntryTag;
import com.baomidou.mybatisplus.extension.service.IService;

/**
* @author Chris Jiang
* @description 针对表【iqs_entry_tag】的数据库操作Service
* @createDate 2025-06-18 14:00:38
*/
public interface EntryTagService extends IService<EntryTag> {

    void removeByWordEntryId(Long entryId);
}

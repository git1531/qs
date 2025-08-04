package com.techstar.ai.iqs.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.techstar.ai.iqs.dto.WordEntryQuery;
import com.techstar.ai.iqs.entity.WordEntry;
import com.baomidou.mybatisplus.extension.service.IService;
import com.techstar.itmg.dtk.mvc.domain.page.PageRequest;

import java.util.List;

/**
 * @author Chris Jiang
 * @description 针对表【iqs_word_entry】的数据库操作Service
 * @createDate 2025-06-18 14:00:32
 */
public interface WordEntryService extends IService<WordEntry> {

    void add(WordEntry wordEntry);

    List<WordEntry> queryByUser(Long userId);

    void updateEntry(WordEntry wordEntry);

    void removeWordEntry(WordEntry wordEntry);

    void changeStatus(Long id, String status);

    IPage<WordEntry> queryPage(PageRequest<WordEntryQuery> query);

    WordEntry detail(Long id);
}

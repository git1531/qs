package com.techstar.ai.iqs.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.techstar.ai.iqs.dto.WordEntryQuery;
import com.techstar.ai.iqs.entity.EntryRule;
import com.techstar.ai.iqs.entity.EntryTag;
import com.techstar.ai.iqs.entity.WordEntry;
import com.techstar.ai.iqs.entity.WordEntryStatus;
import com.techstar.ai.iqs.service.EntryRuleService;
import com.techstar.ai.iqs.service.EntryTagService;
import com.techstar.ai.iqs.service.WordEntryService;
import com.techstar.ai.iqs.mapper.WordEntryMapper;
import com.techstar.itmg.dtk.extend.mvc.mybatis.utils.PageUtils;
import com.techstar.itmg.dtk.mvc.domain.page.PageRequest;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.List;
import java.util.Objects;

/**
 * @author Chris Jiang
 * @description 针对表【iqs_word_entry】的数据库操作Service实现
 * @createDate 2025-06-18 14:00:32
 */
@Service
public class WordEntryServiceImpl extends ServiceImpl<WordEntryMapper, WordEntry> implements WordEntryService {
    @Autowired
    private EntryTagService entryTagService;
    @Autowired
    private EntryRuleService entryRuleService;

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void add(WordEntry wordEntry) {
        Long count = this.lambdaQuery().eq(WordEntry::getName, wordEntry.getName()).count();
        Assert.isTrue(count <= 0, "已存在相同名称的词条");
        wordEntry.setStatus(WordEntryStatus.ENABLED.name());
        this.save(wordEntry);
        if (CollectionUtils.isNotEmpty(wordEntry.getTags())) {
            wordEntry.getTags().forEach(t -> t.setEntryId(wordEntry.getId()));
            this.entryTagService.saveBatch(wordEntry.getTags());
        }
        if (CollectionUtils.isNotEmpty(wordEntry.getRules())) {
            wordEntry.getRules().forEach(t -> t.setEntryId(wordEntry.getId()));
            this.entryRuleService.saveBatch(wordEntry.getRules());
        }
    }

    @Override
    public List<WordEntry> queryByUser(Long userId) {
        WordEntryQuery query = new WordEntryQuery();
        query.setUserId(userId);
        query.setStatus(WordEntryStatus.ENABLED.name());
        return this.baseMapper.query(query);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateEntry(WordEntry wordEntry) {
        WordEntry target = this.lambdaQuery().eq(WordEntry::getName, wordEntry.getName()).one();
        Assert.isTrue(Objects.equals(target.getId(), wordEntry.getId()), "已存在相同名称的词条");
        this.saveOrUpdate(wordEntry);
        this.entryTagService.removeByWordEntryId(wordEntry.getId());
        this.entryRuleService.removeByWordEntryId(wordEntry.getId());
        if (CollectionUtils.isNotEmpty(wordEntry.getTags())) {
            wordEntry.getTags().forEach(t -> t.setEntryId(wordEntry.getId()));
            this.entryTagService.saveBatch(wordEntry.getTags());
        }
        if (CollectionUtils.isNotEmpty(wordEntry.getRules())) {
            wordEntry.getRules().forEach(t -> t.setEntryId(wordEntry.getId()));
            this.entryRuleService.saveBatch(wordEntry.getRules());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void removeWordEntry(WordEntry wordEntry) {
        this.entryTagService.removeByWordEntryId(wordEntry.getId());
        this.entryRuleService.removeByWordEntryId(wordEntry.getId());
        this.removeById(wordEntry.getId());
    }

    @Override
    public void changeStatus(Long id, String status) {
        WordEntry wordEntry = this.getById(id);
        wordEntry.setStatus(status);
        this.updateById(wordEntry);
    }

    @Override
    public IPage<WordEntry> queryPage(PageRequest<WordEntryQuery> query) {
        IPage<WordEntryQuery> page = PageUtils.requestOf(query);
        return this.baseMapper.query(query.getParams(), page);
    }

    @Override
    public WordEntry detail(Long id) {
        WordEntry wordEntry = this.getById(id);
        Assert.notNull(wordEntry, "词条不存在");
        List<EntryRule> rules = this.entryRuleService.lambdaQuery().eq(EntryRule::getEntryId, id).list();
        List<EntryTag> tags = this.entryTagService.lambdaQuery().eq(EntryTag::getEntryId, id).list();
        wordEntry.setRules(rules);
        wordEntry.setTags(tags);
        return wordEntry;
    }

}





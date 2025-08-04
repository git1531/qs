package com.techstar.ai.iqs.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.techstar.ai.iqs.dto.WordEntryQuery;
import com.techstar.ai.iqs.entity.WordEntry;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author Chris Jiang
 * @description 针对表【iqs_word_entry】的数据库操作Mapper
 * @createDate 2025-06-18 14:00:32
 * @Entity com.techstar.ai.iqs.entity.WordEntry
 */
public interface WordEntryMapper extends BaseMapper<WordEntry> {

    IPage<WordEntry> query(@Param("params") WordEntryQuery query, IPage<WordEntryQuery> page);

    List<WordEntry> query(@Param("params") WordEntryQuery query);
}





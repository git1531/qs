package com.techstar.ai.iqs.mapper;

import com.techstar.ai.iqs.entity.EntryRule;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author Chris Jiang
 * @description 针对表【iqs_entry_rule】的数据库操作Mapper
 * @createDate 2025-06-18 14:04:35
 * @Entity com.techstar.ai.iqs.entity.EntryRule
 */
public interface EntryRuleMapper extends BaseMapper<EntryRule> {

    List<EntryRule> findByEntryId(@Param("entryId") Long entryId);
}





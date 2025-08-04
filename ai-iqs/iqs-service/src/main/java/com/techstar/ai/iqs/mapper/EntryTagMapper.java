package com.techstar.ai.iqs.mapper;

import com.techstar.ai.iqs.entity.EntryTag;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
* @author Chris Jiang
* @description 针对表【iqs_entry_tag】的数据库操作Mapper
* @createDate 2025-06-18 14:00:38
* @Entity com.techstar.ai.iqs.entity.EntryTag
*/
public interface EntryTagMapper extends BaseMapper<EntryTag> {

    List<EntryTag> findByEntryId(@Param("entryId") Long entryId);
}





package com.techstar.ai.iqs.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.techstar.ai.iqs.domain.entity.DataHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;


@Mapper
public interface DataHistoryMapper extends BaseMapper<DataHistory> {
    Page<DataHistory> getDataHistoryList(Page<DataHistory> page, @Param("name") String name, @Param("userId") Long userId);
}

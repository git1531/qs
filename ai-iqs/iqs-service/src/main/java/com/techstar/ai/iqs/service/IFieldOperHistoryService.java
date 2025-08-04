package com.techstar.ai.iqs.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.techstar.ai.iqs.entity.FieldOperHistory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public interface IFieldOperHistoryService extends IService<FieldOperHistory> {

    /**
     * 保存字段操作记录，确保每个sqlId+fieldName组合只有一条记录
     * @param fieldOperHistory 字段操作记录
     */
    void saveUniqueBySqlIdAndFieldName(FieldOperHistory fieldOperHistory);

    /**
     * 根据sqlId查询字段操作记录列表
     * @param sqlId SQL ID
     * @return 字段操作记录列表
     */
    List<FieldOperHistory> listBySqlId(String sqlId);

}

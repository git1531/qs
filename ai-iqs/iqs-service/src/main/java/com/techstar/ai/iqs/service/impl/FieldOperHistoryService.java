package com.techstar.ai.iqs.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.techstar.ai.iqs.entity.FieldOperHistory;
import com.techstar.ai.iqs.mapper.FieldOperHistoryMapper;
import com.techstar.ai.iqs.service.IFieldOperHistoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;

@Slf4j
@Service
public class FieldOperHistoryService extends ServiceImpl<FieldOperHistoryMapper, FieldOperHistory> implements IFieldOperHistoryService {

    @Autowired
    private FieldOperHistoryMapper fieldOperHistoryMapper;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional
    public void saveUniqueBySqlIdAndFieldName(FieldOperHistory fieldOperHistory) {
        // 查询是否已存在相同chatId, sqlId和fieldName的记录
        LambdaQueryWrapper<FieldOperHistory> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(FieldOperHistory::getSqlId, fieldOperHistory.getSqlId())
                .eq(FieldOperHistory::getColumnCode, fieldOperHistory.getColumnCode());
        // 如果存在则先删除旧记录
        remove(queryWrapper);
        fieldOperHistory.setOpertime(new Date());
        // 保存新记录
        save(fieldOperHistory);
    }

    @Override
    public List<FieldOperHistory> listBySqlId(String sqlId) {
        LambdaQueryWrapper<FieldOperHistory> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(FieldOperHistory::getSqlId, sqlId);
        return list(queryWrapper);
    }

}

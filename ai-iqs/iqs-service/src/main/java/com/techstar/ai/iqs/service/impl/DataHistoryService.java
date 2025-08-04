package com.techstar.ai.iqs.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONNull;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.techstar.ai.iqs.domain.entity.DataHistory;
import com.techstar.ai.iqs.dto.GenerateDataDTO;
import com.techstar.ai.iqs.dto.QueryDataHistoryDTO;
import com.techstar.ai.iqs.entity.QueryHistory;
import com.techstar.ai.iqs.mapper.DataHistoryMapper;
import com.techstar.ai.iqs.mapper.QueryHistoryMapper;
import com.techstar.ai.iqs.mcp.McpClientService;
import com.techstar.ai.iqs.service.IDataHistoryService;
import com.techstar.itmg.dtk.extend.mvc.mybatis.utils.PageUtils;
import com.techstar.itmg.dtk.mvc.domain.page.PageRequest;
import com.techstar.itmg.dtk.mvc.domain.page.PageResponse;
import com.techstar.itmg.dtk.runtime.context.ContextUtils;

import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class DataHistoryService  extends ServiceImpl<DataHistoryMapper, DataHistory> implements IDataHistoryService {
    @Autowired
    private McpClientService clientService;
    @Autowired
    private QueryHistoryMapper queryHistoryMapper;
    @Value("${iqs.data.history}")
    private String storePath;
    private static final int BATCH_SIZE = 1000;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");


    @Override
    public String generateDataFile(GenerateDataDTO dto) {
        LambdaQueryWrapper<DataHistory> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(DataHistory::getSqlId, dto.getSqlId());
        queryWrapper.eq(DataHistory::getChatId, dto.getChatId());
        queryWrapper.eq(DataHistory::getName, dto.getName());
        List<DataHistory> dataHistoryList = this.list(queryWrapper);
        if(dataHistoryList == null || dataHistoryList.size() == 0 || !dataHistoryList.get(0).getIsSuccess()) {
            DataHistory dataHistory = new DataHistory();
            if(dataHistoryList != null && dataHistoryList.size() > 0) {
                dataHistory = dataHistoryList.get(0);
            } else {
                Long id = IdUtil.getSnowflake(1, 1).nextId();
                dataHistory.setId(id);
                dataHistory.setName(dto.getName());
                dataHistory.setSqlId(dto.getSqlId());
                dataHistory.setChatId(dto.getChatId());
                dataHistory.setFinished(false);
                dataHistory.setCreateDate(new Date());
                dataHistory.setGenerateRate(0);
                dataHistory.setUserId(ContextUtils.getUserContext().getId());
                dataHistory.setStorePath(storePath + "/" + dataHistory.getId() + ".csv");
            }
            dataHistory.setUpdateDate(new Date());
            dataHistory.setIsSuccess(true);
            this.saveOrUpdate(dataHistory);
            final DataHistory finalDataHistory = dataHistory;
            new Thread(() -> {
                try {
                    generateDataFile(finalDataHistory);
                } catch (Exception e) {
                    log.error("数据生成失败!", e);
                }
            }).start();
            return "已经开始生成数据，请稍后查看！";
        } else {
            return "数据正在生成中，请耐心等候!";
        }
    }

    private void generateDataFile(DataHistory dataHistory) {
        // 检查 storePath 对应的目录是否存在，不存在则创建
        File directory = new File(storePath);
        if (!directory.exists()) {
            if (directory.mkdirs()) {
                log.info("成功创建目录: {}", storePath);
            } else {
                log.error("创建目录失败: {}", storePath);
                dataHistory.setFinished(true);
                dataHistory.setIsSuccess(false);
                dataHistory.setGenerateRate(100);
                dataHistory.setUpdateDate(new Date());
                this.updateById(dataHistory);
                return;
            }
        }

        int page = 1;
        List<Map<String, Object>> dataList = new ArrayList<>();
        try (FileOutputStream fos = new FileOutputStream(dataHistory.getStorePath());
             OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
             BufferedWriter writer = new BufferedWriter(osw)) {
            QueryHistory qh = queryHistoryMapper.selectById(dataHistory.getSqlId());
            // 写入 UTF-8 BOM
            fos.write(new byte[] { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF });
            do {
                // 分批获取数据
                McpSchema.TextContent content = (McpSchema.TextContent)clientService.queryDataBySql(qh.getDataSourceId(), qh.getSql(), page, BATCH_SIZE);
                Map<String, Object> dataBatch = JSONUtil.toBean(content.text(), Map.class);
                if(!dataBatch.get("data").equals(JSONNull.NULL)) {
                    dataList = (List<Map<String, Object>>) dataBatch.get("data");
                } else {
                    dataList = new ArrayList<>();
                }
                if (dataList.size() > 0) {
                    log.info("sqlId: {},  page: {}, size: {}, 获取到数据条数: {}", dataHistory.getSqlId(),  page, BATCH_SIZE, dataList.size());
                    // 按批次写入数据
                    for (int i = 0; i < dataList.size(); i++) {
                        String line = getRowData(dataList.get(i), page == 1 && i == 0);
                        writer.write(line);
                        writer.newLine();
                    }
                    // 更新生成进度
                    Long totalElements = Long.parseLong(dataBatch.get("total").toString()) ;
                    int newRate = (int) (((float) page * BATCH_SIZE) / totalElements * 100);
                    dataHistory.setGenerateRate(Math.min(newRate, 100));
                    dataHistory.setUpdateDate(new Date());
                    this.updateById(dataHistory);
                    page++;
                } else {
                    log.info("返回信息：{}", content.text());
                    log.info("sqlId: {},  page: {}, size: {}, 获取到数据条数: {}", dataHistory.getSqlId(), page, BATCH_SIZE, dataList.size());
                }
            } while (dataList.size() == BATCH_SIZE);
        } catch (Exception e) {
            log.error("数据写入文件失败: {}", e.getMessage());
            dataHistory.setFinished(true);
            dataHistory.setIsSuccess(false);
            dataHistory.setGenerateRate(100);
            dataHistory.setUpdateDate(new Date());
            this.updateById(dataHistory);
        }
        // 数据生成完成
        dataHistory.setFinished(true);
        dataHistory.setGenerateRate(100);
        dataHistory.setUpdateDate(new Date());
        // 计算文件大小
        File file = new File(dataHistory.getStorePath());
        if (file.exists()) {
            dataHistory.setFileSize(file.length());
        } else {
            dataHistory.setFileSize(0L);
        }
        this.updateById(dataHistory);
    }


    private String getRowData(Map<String, Object> row, Boolean writeHeader) {
        StringBuilder line = new StringBuilder();
        if (writeHeader) {
            for (String key : row.keySet()) {
                line.append(key).append(",");
            }
            line.deleteCharAt(line.length() - 1); // 删除最后一个逗号
            line.append("\r\n");
        }
        for (Object v : row.values()) {
            line.append(valueToString(v)).append(",");
        }
        if (line.length() > 0) {
            line.deleteCharAt(line.length() - 1); // 删除最后一个逗号
        }
        return line.toString();
    }

    private String valueToString(Object v) {
        if (v instanceof java.util.Date) {
            java.util.Date utilDate = (java.util.Date) v;
            java.time.LocalDateTime localDateTime = utilDate.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
            return localDateTime.format(DATE_TIME_FORMATTER);
        } else if (v instanceof java.sql.Date) {
            java.sql.Date sqlDate = (java.sql.Date) v;
            java.time.LocalDateTime localDateTime = sqlDate.toLocalDate().atStartOfDay();
            return localDateTime.format(DATE_TIME_FORMATTER);
        } else if (v instanceof java.sql.Time) {
            java.sql.Time sqlTime = (java.sql.Time) v;
            java.time.LocalDateTime localDateTime = java.time.LocalDate.now().atTime(sqlTime.toLocalTime());
            return localDateTime.format(DATE_TIME_FORMATTER);
        } else if (v instanceof java.sql.Timestamp) {
            java.sql.Timestamp sqlTimestamp = (java.sql.Timestamp) v;
            java.time.LocalDateTime localDateTime = sqlTimestamp.toLocalDateTime();
            return localDateTime.format(DATE_TIME_FORMATTER);
        } else {
            return v == null ? "" : v.toString();
        }
    }

    @Override
    public PageResponse<DataHistory> getDataHistoryList(PageRequest<QueryDataHistoryDTO> request) {
        Page<DataHistory> page = new Page<>(request.getPage(), request.getSize());
        Page<DataHistory> dataHistoryPage = this.baseMapper.getDataHistoryList(page, request.getParams().getName(), ContextUtils.getUserContext().getId());
        return PageUtils.responseOf(dataHistoryPage);
    }
}

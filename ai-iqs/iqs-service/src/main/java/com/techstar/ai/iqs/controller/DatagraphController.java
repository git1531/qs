package com.techstar.ai.iqs.controller;

import com.alibaba.fastjson.JSON;
import com.techstar.ai.iqs.domain.dto.*;
import com.techstar.ai.iqs.domain.entity.IqsDbGraphVersionHistory;
import com.techstar.ai.iqs.domain.entity.IqsDbInfo;
import com.techstar.ai.iqs.domain.vo.*;
import com.techstar.ai.iqs.dto.ChartRecommendDTO;
import com.techstar.ai.iqs.dto.FieldOperHistoryDTO;
import com.techstar.ai.iqs.entity.FieldOperHistory;
import com.techstar.ai.iqs.service.DatagraphService;
import com.techstar.ai.iqs.service.impl.FieldOperHistoryService;
import com.techstar.itmg.dtk.common.response.ResponseMessage;
import com.techstar.itmg.dtk.common.utils.MessageUtils;
import com.techstar.itmg.dtk.mvc.domain.page.PageRequest;
import com.techstar.itmg.dtk.mvc.domain.page.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @author lilei
 * @create 2en25-06-18-2025/6/18
 */
@Slf4j
@RequestMapping("/datagraph")
@RestController
@Tag(name = "数字视图管理")
public class DatagraphController {

    @Autowired
    private DatagraphService datagraphService;

    @Autowired
    private FieldOperHistoryService fieldOperHistoryService;

    @PostMapping("/allDataSource")
    @Operation(summary = "获取所有数据源", description = "获取所有数据源")
    public List<SimpleIqsDbInfoVO> allDataSource(@RequestBody(required = false) AllDataSourceFilterDto dto) {
        if (dto == null) {
            dto = new AllDataSourceFilterDto(); // 如果没有传入过滤条件，则使用默认值
        }
        List<SimpleIqsDbInfoVO> iqsDbInfos = datagraphService.allDataSource(dto);
        return iqsDbInfos;
    }

    //testConnection
    @PostMapping("/testConnection")
    @Operation(summary = "测试数据源连接", description = "测试数据源连接")
    public TestConnectionVO testConnection(@RequestBody IqsDbInfo iqsDbInfo) {
        return datagraphService.testConnection(iqsDbInfo.getDataSourceId());
    }

    //syncConnection
    @PostMapping("/syncConnection")
    @Operation(summary = "同步数据源连接", description = "同步数据源连接")
    public void syncConnection(@RequestBody IqsDbInfo iqsDbInfo) {
        datagraphService.syncConnection(iqsDbInfo.getDataSourceId());
    }

    //graphById
    @PostMapping("/graphById")
    @Operation(summary = "根据ID获取数字视图", description = "根据ID获取数字视图")
    public IqsDbInfoVO graphById(@RequestBody GraphDbInfoDto iqsDbInfo) {
        return datagraphService.graphById(iqsDbInfo.getDataSourceId(),iqsDbInfo.getVersion());
    }

    //updateGraph
    @PostMapping("/updateGraph")
    @Operation(summary = "更新数字视图", description = "更新数字视图")
    public void updateGraph(@RequestBody IqsDbInfoVO iqsDbInfoVO) {
        datagraphService.updateGraph(iqsDbInfoVO);
    }

    //syncLogs
    @PostMapping("/syncLogs")
    @Operation(summary = "同步日志", description = "同步日志")
    public DBLogsVO syncLogs(@RequestBody IqsDbInfo iqsDbInfo) {
        return datagraphService.syncLogs(iqsDbInfo.getDataSourceId());
    }

    //chatRecommend
    @PostMapping("/chatRecommend")
    @Operation(summary = "推荐图表", description = "推荐图表")
    public ResponseMessage<String> chatRecommend(@RequestBody ChartRecommendDTO chartRecommendDTO) {
        datagraphService.chatRecommend(chartRecommendDTO);
        return MessageUtils.success("推荐成功", "");
    }

    //查询操作列表
    @PostMapping("/queryOperList")
    @Operation(summary = "查询操作列表", description = "查询操作列表")
    public ResponseMessage<List<FieldOperHistory>> queryOperList(@RequestBody FieldOperHistoryDTO fieldOperHistoryDTO) {
        List<FieldOperHistory> fieldOperHistoryList = fieldOperHistoryService.listBySqlId(fieldOperHistoryDTO.getSqlId());
        return MessageUtils.success("查询操作列表", fieldOperHistoryList);
    }

    @PostMapping("/pushAllDataSource")
    @Operation(summary = "推送mcp全量数据", description = "推送mcp全量数据")
    public ResponseMessage<String> pushAllDataSource() {
        datagraphService.pushAllDataSource();
        return MessageUtils.success("推送mcp全量数据成功", "推送mcp全量数据");
    }

    @PostMapping("/graphVersionList")
    @Operation(summary = "获取数字视图版本列表", description = "获取数字视图版本列表")
    public List<IqsDbGraphVersionHistory> graphVersionList(@RequestBody GraphVersionHistoryDto dto) {
        try {
            return datagraphService.graphVersionList(dto.getDataSourceId(),dto.getKeyword());
        }catch (Exception e){
            log.error("获取数字视图版本列表失败，dataSourceId: {}, keyword: {}", dto.getDataSourceId(), dto.getKeyword(), e);
            throw new RuntimeException("获取数字视图版本列表失败" + e.getMessage());
        }
    }

    @PostMapping("/graphVersionDetail")
    @Operation(summary = "获取数字视图版本详情", description = "获取数字视图版本详情")
    public PageResponse graphVersionDetail(@RequestBody PageRequest<GraphVersionRecordDto> page) {
        try {
            return datagraphService.graphVersionDetail(page);
        }catch (Exception e){
            log.error("获取数字视图版本详情失败，page: {}", JSON.toJSONString(page), e);
            throw new RuntimeException("获取数字视图版本详情失败" + e.getMessage());
        }
    }

    //graphVersionCompare
    @PostMapping("/graphVersionCompare")
    @Operation(summary = "比较数字视图版本", description = "比较数字视图版本")
    public GraphVersionCompareVo graphVersionCompare(@RequestBody GraphVersionCompareDto dto) {
        try {
            return datagraphService.graphVersionCompare(dto.getDataSourceId(), dto.getNewVersion(), dto.getOldVersion());
        } catch (Exception e) {
            log.error("比较数字视图版本失败，dataSourceId: {}, newVersion: {}, oldVersion: {}", dto.getDataSourceId(), dto.getNewVersion(), dto.getOldVersion(), e);
            throw new RuntimeException("比较数字视图版本失败" + e.getMessage());
        }
    }


}

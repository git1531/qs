package com.techstar.ai.iqs.chat.controller;

import java.util.List;

import com.techstar.ai.iqs.agent.MsgConsumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.techstar.ai.iqs.chat.service.ChatService;
import com.techstar.ai.iqs.dto.ChatIdDTO;
import com.techstar.ai.iqs.dto.QueryDataDTO;
import com.techstar.ai.iqs.entity.ChatHistory;
import com.techstar.ai.iqs.entity.QueryHistory;
import com.techstar.ai.iqs.mapper.ChatHistoryMapper;
import com.techstar.ai.iqs.mapper.QueryHistoryMapper;
import com.techstar.ai.iqs.mcp.McpClientService;
import com.techstar.ai.iqs.query.bean.QueryObject;
import com.techstar.ai.iqs.query.sse.SseService;
import com.techstar.itmg.dtk.dxp.context.UserContext;
import com.techstar.itmg.dtk.runtime.context.ContextUtils;

import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequestMapping("/v1/chat")
@Controller
@Tag(name = "问数相关接口", description = "问数相关接口")
public class ChatController {

    @Autowired
    private ChatService chatService;

    @Autowired
    private SseService sseService;

    @Autowired
    private McpClientService mcpClientService;

    @Autowired
    private ChatHistoryMapper chatHistoryMapper;

    @Autowired
    private QueryHistoryMapper queryHistoryMapper;

    @Operation(summary = "问数", description = "问数")
    @RequestMapping(value = "/completion", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public @ResponseBody SseEmitter completion(@Validated @RequestBody QueryObject queryObject) {
        SseEmitter sseEmitter = sseService.subscribe(queryObject.getChatId());
        MsgConsumer msgConsumer = new MsgConsumer(sseEmitter);
        chatService.query(queryObject, msgConsumer);
        return sseEmitter;
    }

    @Operation(summary = "问数新接口", description = "问数新接口")
    @RequestMapping(value = "/newcompletion", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public @ResponseBody SseEmitter newcompletion(@Validated @RequestBody QueryObject queryObject) {
        SseEmitter sseEmitter = sseService.subscribe(queryObject.getChatId());
        UserContext userContext = ContextUtils.getUserContext();
        String token = ContextUtils.getContext().getRequest().getToken();
        chatService.asnycQuery(queryObject, new MsgConsumer(sseEmitter), userContext, token);
        return sseEmitter;
    }

    @Operation(summary = "问数统计", description = "问数统计")
    @RequestMapping(value = "/aggregate", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public @ResponseBody SseEmitter aggregateData(@Validated @RequestBody String id) {
        SseEmitter sseEmitter = sseService.subscribe(id);
        chatService.aggregateData(id, new MsgConsumer(sseEmitter));
        return sseEmitter;
    }

    @Operation(summary = "查询表格数据", description = "查询表格数据")
    @PostMapping("/data/query")
    public @ResponseBody Object queryData(@Validated @RequestBody QueryDataDTO queryDataDTO) {

        Object data = "{}";
        QueryHistory queryHistory = queryHistoryMapper.selectById(queryDataDTO.getSqlId());
        if (queryHistory != null) {
            String dataSourceId = queryHistory.getDataSourceId();
            String sql = queryHistory.getSql();
            data = mcpClientService.queryDataBySql(dataSourceId, sql, queryDataDTO.getCurrent(), queryDataDTO.getSize());
            String answer = queryHistory.getAnswer();
            if (answer == null) {
                try {
                    queryHistory.setAnswer(((TextContent) data).text());
                    queryHistoryMapper.updateById(queryHistory);
                } catch (Exception e) {
                    log.error("更新查询结果失败: {}", e.getMessage());
                }
            }
        }
        return data;
    }

    @Operation(summary = "查询会话列表", description = "查询会话列表")
    @PostMapping("/chat/list")
    public @ResponseBody List<ChatHistory> queryData() {
        QueryWrapper<ChatHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.lambda().eq(ChatHistory::getUserId, ContextUtils.getUserContext().getId()).orderByDesc(ChatHistory::getCreateTime);
        List<ChatHistory> chatHistory = chatHistoryMapper.selectList(queryWrapper);
        return chatHistory;
    }

    @Operation(summary = "查询问题列表", description = "查询问题列表")
    @PostMapping("/query/list")
    public @ResponseBody List<QueryHistory> queryData(@RequestBody ChatIdDTO chatIdDTO) {
        QueryWrapper<QueryHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.lambda()
                .eq(QueryHistory::getChatId, chatIdDTO.getChatId())
                .eq(QueryHistory::getType, "1")
                .orderByAsc(QueryHistory::getBeginTime);
        List<QueryHistory> queryHistory = queryHistoryMapper.selectList(queryWrapper);
        return queryHistory;
    }

    @RequestMapping(value = "/sse")
    public String sse() {
        return "sse";
    }

    @Operation(summary = "停止回答", description = "停止回答")
    @PostMapping("/query/stop/{chatId}")
    public @ResponseBody String stop(@PathVariable("chatId") String chatId) {
        chatService.stop(chatId);
        return "停止成功";
    }

}

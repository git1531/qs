package com.techstar.ai.iqs.websocket.server;

import cn.hutool.json.JSONNull;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson2.JSON;
import com.techstar.ai.iqs.agent.AgentMsgConsumer;
import com.techstar.ai.iqs.agent.AgentQuery;
import com.techstar.ai.iqs.agent.AgentSummary;
import com.techstar.ai.iqs.agent.MsgConsumer;
import com.techstar.ai.iqs.chat.service.ChatService;
import com.techstar.ai.iqs.config.RagConfig;
import com.techstar.ai.iqs.mcp.McpClientService;
import com.techstar.ai.iqs.query.bean.QueryObject;
import com.techstar.ai.iqs.service.DatagraphService;
import com.techstar.ai.iqs.sql.AnalyzeSqlLineage;
import com.techstar.ai.iqs.websocket.beans.ReqMessage;
import com.techstar.ai.rag.graphic.buss.aggregate.AggregateSchemaDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExeSqlDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExecuteSqlResult;
import com.techstar.ai.rag.tools.db.ColumnInfo;
import com.techstar.ai.rag.tools.db.TableInfo;
import com.techstar.itmg.dtk.core.utils.JacksonUtils;
import com.techstar.itmg.dtk.dxp.context.EUserType;
import com.techstar.itmg.dtk.dxp.context.UserContext;
import com.techstar.itmg.dtk.extend.comm.base.entity.CommContext;
import com.techstar.itmg.dtk.runtime.context.ContextUtils;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
public class WebSocketHandler extends AbstractWebSocketHandler {
    private static final int TEXT_MESSAGE_SIZE_LIMIT = 10 * 1024 * 1024;
    private AgentQuery agentQuery;
    private ChatService chatService;
    private AgentSummary agentSummary;
    private McpClientService mcpClientService;
    private DatagraphService datagraphService;
    private static final Map<WebSocketSession, String> messageMap = Collections.synchronizedMap(new HashMap<>());

    public WebSocketHandler(ChatService chatService, AgentQuery agentQuery, McpClientService mcpClientService, AgentSummary agentSummary, DatagraphService datagraphService) {
        this.chatService = chatService;
        this.agentQuery = agentQuery;
        this.agentSummary = agentSummary;
        this.mcpClientService = mcpClientService;
        this.datagraphService = datagraphService;
    }

    @Override
    public boolean supportsPartialMessages() {
        return true;
    }

    /**
     * 新连接
     *
     * @param session
     * @throws Exception
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        ConcurrentWebSocketSessionDecorator sessionDecorator = new ConcurrentWebSocketSessionDecorator(session, 512, TEXT_MESSAGE_SIZE_LIMIT);
        session.setTextMessageSizeLimit(TEXT_MESSAGE_SIZE_LIMIT);// 设置传输参数
        super.afterConnectionEstablished(session);
        String remote = session.getRemoteAddress().toString();
        log.info("[WS]客户端连接 [{}]", remote);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        messageMap.remove(session);
        log.info("[WS]客户端断开");
    }

    @SneakyThrows
    private void sendMessage(WebSocketSession session, WebSocketMessage<?> message) {
        try {
            if (session.isOpen()) {
                session.sendMessage(message);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    @Override
    @SneakyThrows
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();
        if (!message.isLast()) {
            log.debug("接收到分片的websocket消息");
            if (messageMap.get(session) == null) {
                messageMap.put(session, payload);
            } else {
                messageMap.put(session, messageMap.get(session) + payload);
            }
            return;
        } else {
            if (messageMap.get(session) != null) {
                messageMap.put(session, messageMap.get(session) + payload);
                payload = messageMap.get(session);
            }
        }
        log.debug("[WS]接收消息大小:{}, {}", messageMap.size(), payload);
        messageMap.remove(session);
        log.debug("[WS]接收消息: {}", payload);

        try {
            CommContext context = (CommContext) session.getAttributes().get("context");
            log.info("收到客户端消息 fromId={}, {}, token={}", session.getId(), payload, context.getToken());
            ReqMessage request = JSON.parseObject(payload, ReqMessage.class);
            /*ExecuteSqlResult executeSqlResult = agentQuery.query(request.getQuestion(), null, null, UUID.randomUUID().toString(), context.getToken());
            McpSchema.TextContent content = (McpSchema.TextContent) mcpClientService.queryDataBySql(executeSqlResult.getDataSourceId(), executeSqlResult.getSql(), 1, 50);
            JSONObject jsonObject = new JSONObject(content.text());
            String dataJson = "";
            if (jsonObject.get("data") != null && jsonObject.get("data") != JSONNull.class) {
                dataJson = jsonObject.getJSONArray("data").toJSONString(0);
            }
            String pormpt = "";
            if (StringUtils.isNotBlank(dataJson)) {
                pormpt = "通过给你的数据进行数据的总结，深度发现数据的规律，对数据进行分析，最后生成最有意义的统计SQL，并以@结尾。以下为数据:" + dataJson;
            } else {
                pormpt = "通过给你的数据表字段描述信息，推断生成最有意义的统计SQL，并以@结尾。";
            }
            System.err.println(pormpt);
            AggregateSchemaDeploy deploy = new AggregateSchemaDeploy();
            deploy.setOriginSql(executeSqlResult.getSql());
            deploy.setVirtualTableId(UUID.randomUUID().toString());
            deploy.setVirtualTableSchema(getTableInfo(content, executeSqlResult));
            deploy.setTableSchemas(getPhysicalTableMap(executeSqlResult));
            ExeSqlDeploy exeSqlDeploy = datagraphService.queryExeSqlDeploy(executeSqlResult.getDataSourceId());
            AgentMsgConsumer agentMsgConsumer = new AgentMsgConsumer(session);
            agentSummary.query(pormpt, agentMsgConsumer, deploy, exeSqlDeploy);*/
            // --------------
            UserContext userContext = new UserContext();
            userContext.setId(context.getUserId());
            userContext.setName(context.getUserName());
            userContext.setAccount(context.getAccount());
            userContext.setUserType(context.getUserType());
            userContext.setTenantId(context.getTenantId());
            userContext.setTenantName(context.getTenantName());
            userContext.setMainOrgId(context.getOrgId());
            userContext.setMainOrgName(context.getOrgName());
            userContext.setRoleIds(context.getRoleIds());
            userContext.setGroupIds(context.getGroupIds());
            userContext.setSessionId(context.getSessionId());

            String question = request.getQuestion();
            QueryObject queryObject = new QueryObject();
            queryObject.setQuestion(question);
            queryObject.setChatId(UUID.randomUUID().toString());

            MsgConsumer msgConsumer = new MsgConsumer();
            msgConsumer.setOnMessage(msg -> {
                //{"code":0,"sqlId":"96e7eaf7-1d7b-4cea-b465-b747d96e2d16","sql":"SELECT count(score_id) as count FROM chengdu_school_student_scores","chatId":"702a760fe8e3d4c2b0aeda826b97460d","title":"学生成绩表记录数","agg":"false","fields":"[{\"description\":\"记录总数\",\"name\":\"count\",\"type\":\"number\"}]"}
                if (JSONUtil.isJson(msg)) {
                    log.warn("Question={}, 智能体执行结果={}", question, msg);
                    JSONObject jObj = JSONUtil.parseObj(msg);
                    if (jObj.getInt("code") != 0) {
                        sendMessage(session, new TextMessage("@"));
                        return;
                    }
                    String sqlId = jObj.getStr("sqlId");
                    log.warn("sqlId={}, 执行总结.", sqlId);
                    final boolean[] star_summary = {false};
                    msgConsumer.setOnMessage(summary -> {
                        //<title>common_summary_node</title> 总结内容开始
                        //<<_                                总结内容结束
                        if (!star_summary[0] && summary.startsWith("<title>common_summary_node</title>")) {
                            star_summary[0] = true;
                            return;
                        }
                        if (star_summary[0] && summary.startsWith("<<_")) {
                            sendMessage(session, new TextMessage("@"));
                            return;
                        }
                        if (star_summary[0]) {
                            sendMessage(session, new TextMessage(summary));
                        }
                    });
                    chatService.aggregateData(sqlId, msgConsumer);
                }
            });
            chatService.asnycQuery(queryObject, msgConsumer, userContext, context.getToken());
        } catch (Exception ex) {
            session.sendMessage(new TextMessage("@"));
            log.error("错误", ex);
        }
    }

    private Map<String, TableInfo> getPhysicalTableMap(ExecuteSqlResult result) throws Exception {
        AnalyzeSqlLineage asl = new AnalyzeSqlLineage(result.getSql());
        List<String> tableNames = asl.getPhysicalTables().stream().map(t -> t.getName().toUpperCase()).collect(Collectors.toList());
        Map<String, TableInfo> tableMap = new HashMap<>();
        List<TableInfo> tables = datagraphService.queryTableInfos(result.getDataSourceId(), false);
        tables = tables.stream().filter(tableInfo -> tableNames.contains(tableInfo.getName().toUpperCase())).collect(Collectors.toList());
        tables.forEach(tableInfo -> {
            tableMap.put(tableInfo.getName(), tableInfo);
        });
        return tableMap;
    }

    private TableInfo getTableInfo(McpSchema.TextContent content, ExecuteSqlResult result) {
        TableInfo tableInfo = new TableInfo();
        List<List<String>> dataList = convertData(content);
        tableInfo.setDataSourceId(result.getDataSourceId());
        tableInfo.setData(dataList);
        tableInfo.setName(result.getTableName());
        int index = 0;
        List<ColumnInfo> columnInfos = new ArrayList<>();
        for (int i = 0; i < result.getFields().size(); i++) {
            ColumnInfo ci = new ColumnInfo();
            ci.setName(result.getFields().get(i).getName());
            ci.setDataType(result.getFields().get(i).getType());
            ci.setDescription(result.getFields().get(i).getDescription());
            ci.setIdx(++index);
            columnInfos.add(ci);
        }
        tableInfo.setFields(columnInfos);
        return tableInfo;
    }

    private List<List<String>> convertData(McpSchema.TextContent content) {
        List<List<String>> data = new ArrayList<>();
        List<Map<String, Object>> dataList = new ArrayList<>();
        Map<String, Object> dataBatch = JSONUtil.toBean(content.text(), Map.class);
        if (!dataBatch.get("data").equals(JSONNull.NULL)) {
            dataList = (List<Map<String, Object>>) dataBatch.get("data");
            for (Map<String, Object> dataItem : dataList) {
                List<String> dataRow = new ArrayList<>();
                for (String key : dataItem.keySet()) {
                    dataRow.add(dataItem.get(key).toString());
                }
                data.add(dataRow);
            }
        }
        return data;
    }

}
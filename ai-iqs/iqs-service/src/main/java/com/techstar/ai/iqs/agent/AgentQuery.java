package com.techstar.ai.iqs.agent;

import com.techstar.ai.iqs.service.DatagraphService;
import com.techstar.ai.rag.api.RagClientApi;
import com.techstar.ai.rag.config.RagConnConfig;
import com.techstar.ai.rag.graphic.agent.BaseAgent;
import com.techstar.ai.rag.graphic.agent.SqlGraphAgentBuilder;
import com.techstar.ai.rag.graphic.buss.inferDb.InferDbDeploy;
import com.techstar.ai.rag.graphic.buss.inferDb.InferDbSourceNode;
import com.techstar.ai.rag.graphic.buss.plan.DbSchemaDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExeSqlDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExecuteSqlResult;
import com.techstar.ai.rag.graphic.node.NodeConfig;
import com.techstar.ai.rag.processor.agent.StructuredObject;
import com.techstar.ai.suggest.common.jdbc.DS;
import com.techstar.ai.suggest.common.jdbc.DatasourceFetcher;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.bsc.langgraph4j.GraphStateException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AgentQuery {

    @Autowired
    private DatagraphService datagraphService;
    @Autowired
    private DatasourceFetcher datasourceFetcher;
    @Value("${rag.setting.model}")
    private String llmModel;

    @Value("${rag.conn.baseUrl}")
    private String ragBaseUrl;

    private NodeConfig nc;

    public static final String EXCEPTION_END_FLAG = "<<_exception_end_>>";
    public static final String NORMAL_END_FLAG = "<<_normal_end_>>";
    public static final String STOP_FLAG = "<<_stop_end_>>";

    private Map<String, AgentInfo> agentMap = new HashMap<>();

//	public ExecuteSqlResult query(String question, SseEmitter emitter) {
//		return query(question, emitter, null);
//	}

    public synchronized void stop(String agentId) {
        AgentInfo agentInfo = agentMap.get(agentId);
        if (agentInfo == null) {
            log.info("没有找到对应的agent信息，无法停止回答: agentId = {}", agentId);
            return;
        }
        BaseAgent agent = agentInfo.getAgent();
        if (agent != null) {
            log.info("找到agent = " + agent + ", 开始停止回答...");
            MsgConsumer msgConsumer = agentInfo.getMsgConsumer();
            if (Objects.nonNull(msgConsumer)) {
                msgConsumer.accept(MsgVo.ofMsg(STOP_FLAG));
                msgConsumer.complete();
            }
            agent.cancel();
        }
    }

    public synchronized void begin(String agentId, AgentInfo agentInfo) {
        agentMap.put(agentId, agentInfo);
        log.info("放入智能体到Map中: agentId = {}, agent = {}, size = {}", agentId, agentInfo.getAgent(), agentMap.size());
    }

    public synchronized void remove(String agentId) {
        agentMap.remove(agentId);
    }

    /**
     * 执行SQL查询
     *
     * @param question     查询问题
     * @param msgConsumer  SSE事件发送器
     * @param dataSourceId 数据源ID
     * @return 执行SQL结果
     */

    public ExecuteSqlResult query(String question, MsgConsumer msgConsumer, String dataSourceId, String agentId, String token) {
        ExecuteSqlResult sqlResult = null;
        BaseAgent agent = null;
        AgentInfo agentInfo = null;
        try {
            agentInfo = init(msgConsumer, token);
            if (StringUtils.isNotBlank(dataSourceId)) {
                agentInfo.getAgent().updateConfig(InferDbSourceNode.NODE_NAME, InferDbSourceNode.CONFIG_SOURCE_ID, dataSourceId);
            }
            agent = agentInfo.getAgent();
            begin(agentId, agentInfo);
        } catch (GraphStateException e) {
            log.info("错误", e);
        }
        //AgentMsgConsumer a = agentInfo.getAgentMsgConsumer();
        StructuredObject obj = null;
        Boolean isCancel = false;
        try {
            obj = agent.run(question);
            if (obj != null) {
                isCancel = obj.isCancel();
                if (obj.getValue() == null && isCancel) {
                    sqlResult = new ExecuteSqlResult();
                    sqlResult.setDataSourceId(dataSourceId);
                } else {
                    sqlResult = (ExecuteSqlResult) obj.getValue();
                }
                sqlResult.setCanceled(isCancel);
                if (isCancel) {
                    log.info("用户进行了停止操作，相应回答停止");
                    msgConsumer.getBuffer().append("$$$#$$$").append(STOP_FLAG);
                    sqlResult.setProcess(msgConsumer.getBuffer().toString());
                    // emitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(STOP_FLAG));
                    return sqlResult;
                } else {
                    msgConsumer.getBuffer().append("$$$#$$$").append(NORMAL_END_FLAG);
                    // emitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(NORMAL_END_FLAG));
                }
                sqlResult.setProcess(msgConsumer.getBuffer().toString());
                printResult(obj);
            } else {
                msgConsumer.getBuffer().append("$$$#$$$").append(NORMAL_END_FLAG);
                sqlResult = new ExecuteSqlResult();
                sqlResult.setDataSourceId(dataSourceId);
                sqlResult.setProcess(msgConsumer.getBuffer().toString());
                sqlResult.setCanceled(false);
            }
        } catch (Exception e) {
            sqlResult = new ExecuteSqlResult();
            msgConsumer.getBuffer().append("$$$#$$$").append(EXCEPTION_END_FLAG);
            sqlResult.setProcess(msgConsumer.getBuffer().toString());
            sqlResult.setDataSourceId(dataSourceId);
            msgConsumer.accept(MsgVo.ofMsg(EXCEPTION_END_FLAG));
            log.info("=======发送sse消息发生错误,发送结束标记==========>: msg={}", EXCEPTION_END_FLAG);
            log.error("错误", e);
        } finally {
            remove(agentId);
        }
        return sqlResult;
    }

    private AgentInfo init(MsgConsumer msgConsumer, String token) throws GraphStateException {
        NodeConfig nodeConfig = new NodeConfig();
        RagConnConfig conn = new RagConnConfig(ragBaseUrl);
        RagClientApi ragClientApi = new RagClientApi(conn);
        nodeConfig.setEngine(new RagShareService(ragClientApi));
        nodeConfig.setLlmModelName(llmModel);
        // 注册消息消费者
        //AgentMsgConsumer agentMsgConsumer = new AgentMsgConsumer(sseEmitter);
        //nodeConfig.setMsgConsumer(agentMsgConsumer);
        nodeConfig.setMsgConsumer(s -> msgConsumer.accept(MsgVo.ofMsg(s)));

        List<InferDbDeploy> inferDbDeploys = datagraphService.queryInferDbDeployList();
        Map<String, DS> stringDSMap = datasourceFetcher.fetchMap(token);
        for (int i = inferDbDeploys.size() - 1; i >= 0; i--) {
            InferDbDeploy inferDbDeploy = inferDbDeploys.get(i);
            DS ds = stringDSMap.get(inferDbDeploy.getSourceId());
            if (ds == null) {
                inferDbDeploys.remove(i);
            }
        }
        log.warn("可用数据源={}", inferDbDeploys.stream().map(x -> x.getSourceId()).collect(Collectors.joining(",")));
        List<DbSchemaDeploy> dbSchemaDeploys = datagraphService.queryDbSchemaDeployList();
        List<ExeSqlDeploy> exeSqlDeploys = null;
        try {
            exeSqlDeploys = datagraphService.queryExeSqlDeployList();
        } catch (Exception e) {
            log.error("获取数据源信息失败", e);
        }

        SqlGraphAgentBuilder sqlGraphAgentBuilder = new SqlGraphAgentBuilder(nodeConfig, inferDbDeploys,
                dbSchemaDeploys, "produceSql", exeSqlDeploys, false, true);

        AgentInfo agentInfo = new AgentInfo();
        agentInfo.setAgent(sqlGraphAgentBuilder.build());
        //agentInfo.setSseEmitter(sseEmitter);
        //agentInfo.setAgentMsgConsumer(agentMsgConsumer);
        agentInfo.setMsgConsumer(msgConsumer);
        return agentInfo;
    }

    private void printResult(StructuredObject lastResult) {
        if (lastResult != null && lastResult.getValue() != null) {
            System.out.println("===========结构化输出结果：======================\n");
            ExecuteSqlResult sqlResult = (ExecuteSqlResult) lastResult.getValue();
            System.out.println("最后Sql为: " + sqlResult.getSql());
            System.out.println("最后标题为: " + sqlResult.getTitle());
            System.out.println("最后字段为: " + sqlResult.getFields());
        } else {
            System.out.println("无结构化结果.");
        }
    }

    @Getter
    @Setter
    static class AgentInfo {
        private BaseAgent agent;
        //private SseEmitter sseEmitter;
        //private AgentMsgConsumer agentMsgConsumer;
        private MsgConsumer msgConsumer;
    }

}

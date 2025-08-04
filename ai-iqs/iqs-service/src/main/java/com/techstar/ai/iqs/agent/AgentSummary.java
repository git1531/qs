package com.techstar.ai.iqs.agent;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.techstar.ai.rag.api.RagClientApi;
import com.techstar.ai.rag.config.RagConnConfig;
import com.techstar.ai.rag.graphic.agent.BaseAgent;
import com.techstar.ai.rag.graphic.agent.SqlSummaryAgentBuilder;
import com.techstar.ai.rag.graphic.buss.aggregate.AggregateSchemaDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExeSqlDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExecuteSqlResult;
import com.techstar.ai.rag.graphic.node.NodeConfig;
import com.techstar.ai.rag.processor.agent.StructuredObject;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.bsc.langgraph4j.GraphStateException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Slf4j
@Service
public class AgentSummary  {
    @Value("${rag.setting.model}")
    private String llmModel;

    @Value("${rag.conn.baseUrl}")
    private String ragBaseUrl;

    @Value("${rag.mcp.baseUrl:http://172.16.206.20:17001}")
    private String mcpBaseUrl;

    private WebClient webClient;
    @PostConstruct
    private void init() {
        webClient = WebClient.builder().baseUrl(mcpBaseUrl).build();
    }


    public ExecuteSqlResult query(String question, AgentMsgConsumer agentMsgConsumer, AggregateSchemaDeploy schemaDeploy, ExeSqlDeploy exeSqlDeploy) {
        //同步数据
        String id = generateMySqlId();
        schemaDeploy.setVirtualTableId(id);
        schemaDeploy.getVirtualTableSchema().setName(id);
        schemaDeploy.setOriginQuery(question);
        log.info("开始同步数据");
        SyncAggregateSchema(schemaDeploy);
        log.info("同步数据完成");
        NodeConfig nodeConfig = new NodeConfig();
        RagConnConfig conn = new RagConnConfig(ragBaseUrl);
        RagClientApi ragClientApi = new RagClientApi(conn);
        nodeConfig.setEngine(new RagShareService(ragClientApi));
        nodeConfig.setLlmModelName(llmModel);
        // 注册消息消费者
        nodeConfig.setMsgConsumer(agentMsgConsumer);
        log.info("调用 summaryAgentBuilder 使用 queryAggregateSql 工具！");
        try {
            SqlSummaryAgentBuilder summaryAgentBuilder = new SqlSummaryAgentBuilder(nodeConfig, schemaDeploy, "queryAggregateSql", exeSqlDeploy);
            BaseAgent agent = summaryAgentBuilder.build();
            StructuredObject obj = agent.run(question);
            ExecuteSqlResult result = null;
            if (obj != null && obj.getValue() != null) {
                result = (ExecuteSqlResult) obj.getValue();
            }
            return result;
        } catch (Exception e) {
            log.error("执行聚合sql错误", e);
        }
        log.info("准备移除聚合统计配置信息!");
        removeAggregateSchema(id);
        log.info("移除聚合统计配置信息!");
        return null;
    }

    public String generateMySqlId() {
        Long id = DefaultIdentifierGenerator.getInstance().nextId(IdType.ASSIGN_ID);
        return "table_" + id;
    }

    private void SyncAggregateSchema(AggregateSchemaDeploy schemaDeploy) {
        try {
            webClient.post()
                .uri("/sync/aggregate/add")
                .bodyValue(schemaDeploy)
                .retrieve()
                .bodyToFlux(String.class)
                .blockLast();
        } catch (Exception e) {
            log.error("同步聚合统计数据发生异常:{}", e.getMessage());
        }
    }

    private void removeAggregateSchema(String  virtualTableId) {
        try {
            webClient.post()
                .uri("/sync/aggregate/remove")
                .bodyValue(virtualTableId)
                .retrieve()
                .bodyToFlux(String.class)
                .blockLast();
        } catch (Exception e) {
            log.error("移除聚合统计数据发生异常:{}", e.getMessage());
        }
    }
}

package com.techstar.ai.iqs.chat.service.impl;

import cn.hutool.json.JSONNull;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.techstar.ai.iqs.agent.*;
import com.techstar.ai.iqs.bean.Operation;
import com.techstar.ai.iqs.bean.OperationEnum;
import com.techstar.ai.iqs.bean.SqlInfo;
import com.techstar.ai.iqs.chat.service.ChatService;
import com.techstar.ai.iqs.chat.service.TableHeatService;
import com.techstar.ai.iqs.entity.*;
import com.techstar.ai.iqs.mapper.ChatHistoryMapper;
import com.techstar.ai.iqs.mapper.FieldOperHistoryMapper;
import com.techstar.ai.iqs.mapper.QueryHistoryMapper;
import com.techstar.ai.iqs.mcp.McpClientService;
import com.techstar.ai.iqs.query.bean.QueryObject;
import com.techstar.ai.iqs.query.sse.SseService;
import com.techstar.ai.iqs.service.DatagraphService;
import com.techstar.ai.iqs.service.WordEntryService;
import com.techstar.ai.iqs.sql.AnalyzeSqlLineage;
import com.techstar.ai.iqs.vo.ResultVO;
import com.techstar.ai.rag.graphic.buss.aggregate.AggregateSchemaDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExeSqlDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExecuteSqlField;
import com.techstar.ai.rag.graphic.buss.text2sql.ExecuteSqlResult;
import com.techstar.ai.rag.tools.db.ColumnInfo;
import com.techstar.ai.rag.tools.db.TableInfo;
import com.techstar.itmg.dtk.core.utils.JacksonUtils;
import com.techstar.itmg.dtk.dxp.context.UserContext;
import com.techstar.itmg.dtk.runtime.context.ContextHolder;
import com.techstar.itmg.dtk.runtime.context.ContextUtils;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.SetUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ChatServiceImpl implements ChatService {

    @Autowired
    private SseService sseService;

    @Autowired
    private McpClientService mcpClientService;

    @Autowired
    private ChatHistoryMapper chatHistoryMapper;

    @Autowired
    private QueryHistoryMapper queryHistoryMapper;

    @Autowired
    private WordEntryService wordEntryService;

    @Autowired
    private FieldOperHistoryMapper fieldOperHistoryMapper;

    private ExecutorService executor = Executors.newFixedThreadPool(10);

    @Autowired
    private ContextHolder contextHolder;

    @Autowired
    private AgentQuery agentQuery;

    @Autowired
    private AgentSummary agentSummary;
    @Autowired
    private DatagraphService datagraphService;

    @Autowired
    private TableHeatService tableHeatService;

    private OperationEnum operate(Operation operation) {
        OperationEnum operationEnum = null;
        if (operation == null) {
            return operationEnum;
        }
        String operateCode = operation.getOperateCode();
        String columnName = operation.getColumnName();
        String sqlId = operation.getSqlId();
        //属于引用操作或者是聚合操作
        if (StringUtils.hasText(sqlId)) {
            // 属于聚合操作
            if (StringUtils.hasText(operateCode) && StringUtils.hasText(columnName)) {
                QueryWrapper<FieldOperHistory> queryWrapper = new QueryWrapper<>();
                queryWrapper.lambda().eq(FieldOperHistory::getSqlId, sqlId)
                        .eq(FieldOperHistory::getColumnCode, columnName);
                FieldOperHistory fieldOperHistory = fieldOperHistoryMapper.selectOne(queryWrapper);
                if (fieldOperHistory == null) {
                    fieldOperHistory = new FieldOperHistory();
                    fieldOperHistory.setColumnCode(columnName);
                    fieldOperHistory.setOper(operateCode);
                    fieldOperHistory.setOpertime(new Date());
                    fieldOperHistory.setSqlId(sqlId);
                    fieldOperHistoryMapper.insert(fieldOperHistory);
                } else {
                    fieldOperHistory.setOpertime(new Date());
                    fieldOperHistory.setOper(operateCode);
                    fieldOperHistoryMapper.updateById(fieldOperHistory);
                }
                //属于引用操作
            } else {
                return OperationEnum.ref;
            }
        } else {
            return operationEnum;
        }
        return OperationEnum.fromCode(operateCode);
    }

    public void asnycQuery(QueryObject queryObject, MsgConsumer msgConsumer, UserContext userContext, String token) {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                newquery(queryObject, msgConsumer, userContext, token);
            }
        });
    }

    public void aggregateData(String id, MsgConsumer msgConsumer) {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                runAggregateData(id, msgConsumer);
            }
        });
    }

    public MsgConsumer runAggregateData(String id, MsgConsumer msgConsumer) {
        try {
            log.info("runAggregateData id={}", id);
            QueryHistory qh = queryHistoryMapper.selectById(id);
            if (qh == null) {
                throw new RuntimeException("查询记录不存在");
            }
            List<ExecuteSqlField> fields = JSON.parseArray(qh.getFields(), ExecuteSqlField.class);
            McpSchema.TextContent content = (McpSchema.TextContent) mcpClientService.queryDataBySql(qh.getDataSourceId(), qh.getSql(), 1, 200);
            AggregateSchemaDeploy deploy = new AggregateSchemaDeploy();
            deploy.setOriginSql(qh.getSql());
            deploy.setVirtualTableId(UUID.randomUUID().toString());
            deploy.setVirtualTableSchema(getTableInfo(content, qh, fields));
            deploy.setTableSchemas(getPhysicalTableMap(qh));
            ExeSqlDeploy exeSqlDeploy = datagraphService.queryExeSqlDeploy(qh.getDataSourceId());
            StringBuilder aggregateResult = new StringBuilder();
            AgentMsgConsumer agentMsgConsumer = new AgentMsgConsumer() {
                @Override
                public void accept(String msg) {
                    try {
                        aggregateResult.append(msg).append("$$$#$$$");
                        msgConsumer.accept(MsgVo.ofMsg(msg));
                        //sseEmitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(msg));
                    } catch (Exception e) {
                        log.error("发送事件失败: msg={}, error={}", msg, e.getMessage(), e);
                    }
                }
            };
            log.info("数据准备完毕，开始调用builder查询!");
            agentSummary.query("对数据进行总结", agentMsgConsumer, deploy, exeSqlDeploy);
            //sseEmitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(AgentQuery.NORMAL_END_FLAG));
            msgConsumer.accept(MsgVo.ofMsg(AgentQuery.NORMAL_END_FLAG));
            log.info("查询总结智能体返回信息:{}", aggregateResult.toString());
            qh.setAggregateAnswer(aggregateResult.toString());
            queryHistoryMapper.updateById(qh);
        } catch (Exception e) {
            log.error("错误", e);
        }
        //sseEmitter.complete();
        msgConsumer.complete();
        return msgConsumer;
    }

    public MsgConsumer newquery(QueryObject queryObject, MsgConsumer msgConsumer, UserContext userContext, String token) {
        contextHolder.initContext().getRequest().getCredential().setUserContext(userContext);
        LocalDateTime beginTime = LocalDateTime.now();
        ResultVO resultVO = new ResultVO();
        Operation operation = queryObject.getOperation();
        // 1.先解析是否前端进行排序、聚合操作
        OperationEnum operationEnum = operate(operation);
        String question = queryObject.getQuestion();
        ExecuteSqlResult sqlResult = null;
        QueryHistory queryHistory = new QueryHistory();
        if (operationEnum != null) {
            String sqlId = operation.getSqlId();
            queryHistory = queryHistoryMapper.selectById(sqlId);
            if (queryHistory == null) {
                throw new RuntimeException("查询记录不存在");
            }
            String inSQl = queryHistory.getSql();
            String questionWrapper = "";
            //如果是引用操作
            if (operationEnum == OperationEnum.ref) {
                questionWrapper = "我有以下SQL: " + inSQl + "，我现在要根据前面语句查询如下信息：" + question;
            } else {
                questionWrapper = "我有以下SQL: " + inSQl + "，请根据这个SQL和表结构信息按如下要求生成聚合SQL，(根据系统提示词要求，生成的SQL一定要包含我给你的SQL，生成的SQL对应的数据一定是我给你SQL对应的数据范围内)：" + question;
                processQuestion(question);
                questionWrapper = "我有以下SQL: " + inSQl + "，请根据这个SQL和表结构信息按如下要求生成聚合SQL，(根据系统提示词要求，生成的SQL一定要包含我给你的SQL，生成的SQL对应的数据一定是我给你SQL对应的数据范围内)，问题为：" + question;
            }

            String queryId = UUID.randomUUID().toString();
            log.info("根据操作生成的SQL: {}", questionWrapper);
            sqlResult = agentQuery.query(questionWrapper, msgConsumer, queryObject.getDataSourceId(), queryObject.getChatId(), token);
            String process = sqlResult.getProcess();
            sqlResult.setProcess("");

            SqlInfo sqlInfo = new SqlInfo();
            sqlInfo.setChatId(queryObject.getChatId());
            sqlInfo.setCreateTime(LocalDateTime.now());
            sqlInfo.setDataSourceId(sqlResult.getDataSourceId());
            sqlInfo.setId(queryId);
            sqlInfo.setSql(sqlResult.getSql());
            sqlInfo.setTitle(sqlResult.getTitle());
            resultVO.setSql(sqlInfo.getSql());
            resultVO.setSqlId(sqlInfo.getId());
            resultVO.setChatId(sqlInfo.getChatId());
            resultVO.setTitle(sqlInfo.getTitle());
            resultVO.setCode(StringUtils.hasText(sqlInfo.getSql()) ? 0 : 1001);

            if (operationEnum == OperationEnum.desc || operationEnum == OperationEnum.asc) {
                resultVO.setAgg("false");
            } else {
                resultVO.setAgg("true");
            }
            QueryHistory qh = new QueryHistory();
            qh.setQuestion(queryObject.getQuestion());
            LocalDateTime endTime = LocalDateTime.now();
            qh.setBeginTime(beginTime);
            qh.setEndTime(endTime);
            qh.setChatId(queryHistory.getChatId());
            qh.setSql(sqlInfo.getSql());
            qh.setDataSourceId(sqlInfo.getDataSourceId());
            qh.setId(queryId);
            qh.setTitle(sqlInfo.getTitle());
            qh.setType("1");
            qh.setAgg(resultVO.getAgg());
            qh.setAgent("true");
            qh.setProcess(process);
            qh.setFields(sqlInfo.getFields());
            qh.setCode(resultVO.getCode());
            queryHistoryMapper.insert(qh);
            queryHistory = qh;
        } else {
            String wordEntryStr = getWordEntry(queryObject.getQuestion(), userContext);
            /** 解析词条 */

            String queryId = UUID.randomUUID().toString();
            String questionWrapper = "我的问题是：" + queryObject.getQuestion() + "， " + wordEntryStr;
            log.info("解析出提示词为: {}", wordEntryStr);
            sqlResult = agentQuery.query(questionWrapper, msgConsumer, queryObject.getDataSourceId(), queryObject.getChatId(), token);
            String process = sqlResult.getProcess();
            sqlResult.setProcess("");

            SqlInfo sqlInfo = new SqlInfo();
            sqlInfo.setChatId(queryObject.getChatId());
            sqlInfo.setCreateTime(LocalDateTime.now());
            sqlInfo.setDataSourceId(sqlResult.getDataSourceId());
            sqlInfo.setFields(JSON.toJSONString(sqlResult.getFields()));
            sqlInfo.setId(queryId);
            sqlInfo.setSql(sqlResult.getSql());
            sqlInfo.setTitle(sqlResult.getTitle());
            resultVO.setSql(sqlInfo.getSql());
            resultVO.setSqlId(sqlInfo.getId());
            resultVO.setChatId(sqlInfo.getChatId());
            resultVO.setTitle(sqlInfo.getTitle());
            resultVO.setAgg("false");
            resultVO.setFields(sqlInfo.getFields());
            resultVO.setCode(StringUtils.hasText(sqlInfo.getSql()) ? 0 : 1001);

            ChatHistory chatHistory = chatHistoryMapper.selectById(queryObject.getChatId());
            if (chatHistory == null) {
                chatHistory = new ChatHistory();
                chatHistory.setCreateTime(LocalDateTime.now());
                chatHistory.setId(sqlInfo.getChatId());
                chatHistory.setName(queryObject.getQuestion());
                chatHistory.setUserId(userContext.getId());
                chatHistoryMapper.insert(chatHistory);
            }
            queryHistory.setQuestion(queryObject.getQuestion());
            LocalDateTime endTime = LocalDateTime.now();
            queryHistory.setBeginTime(beginTime);
            queryHistory.setEndTime(endTime);
            queryHistory.setChatId(chatHistory.getId());
            queryHistory.setSql(sqlInfo.getSql());
            queryHistory.setDataSourceId(sqlInfo.getDataSourceId());
            queryHistory.setId(queryId);
            queryHistory.setTitle(sqlInfo.getTitle());
            queryHistory.setType("1");
            queryHistory.setAgg(resultVO.getAgg());
            queryHistory.setFields(sqlInfo.getFields());
            queryHistory.setAgent("true");
            queryHistory.setProcess(process);
            queryHistory.setCode(resultVO.getCode());
            queryHistoryMapper.insert(queryHistory);
        }
        try {
            msgConsumer.accept(MsgVo.ofMsg(JacksonUtils.toJson(resultVO)));
            //sseEmitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(JacksonUtils.toJson(resultVO)));
            if (sqlResult.getCanceled()) {
                //sseEmitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(AgentQuery.STOP_FLAG));
            } else {
                //sseEmitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(AgentQuery.NORMAL_END_FLAG));
                msgConsumer.accept(MsgVo.ofMsg(AgentQuery.NORMAL_END_FLAG));
            }
            //sseEmitter.complete();
            msgConsumer.complete();
        } catch (Exception e) {
            log.error("错误", e);
        }
        tableHeatService.recordTableHeat(resultVO, queryObject.getDataSourceId());
        return msgConsumer;
    }

    private Map<String, TableInfo> getPhysicalTableMap(QueryHistory result) throws Exception {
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

    private TableInfo getTableInfo(McpSchema.TextContent content, QueryHistory result, List<ExecuteSqlField> fields) {
        TableInfo tableInfo = new TableInfo();
        List<List<String>> dataList = convertData(content);
        tableInfo.setDataSourceId(result.getDataSourceId());
        tableInfo.setData(dataList);
        int index = 0;
        List<ColumnInfo> columnInfos = new ArrayList<>();
        for (int i = 0; i < fields.size(); i++) {
            ColumnInfo ci = new ColumnInfo();
            ci.setName(fields.get(i).getName());
            ci.setDataType(fields.get(i).getType());
            ci.setDescription(fields.get(i).getDescription());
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

    public MsgConsumer query(QueryObject queryObject, MsgConsumer msgConsumer) {
        String dataSourceId = queryObject.getDataSourceId();
        LocalDateTime beginTime = LocalDateTime.now();
        ResultVO resultVO = new ResultVO();
        Operation operation = queryObject.getOperation();
        // 1.先解析是否前端进行排序、聚合操作
        OperationEnum operationEnum = operate(operation);
        String question = queryObject.getQuestion();
        if (operationEnum != null) {
            String sqlId = operation.getSqlId();
            QueryHistory qh = queryHistoryMapper.selectById(sqlId);
            if (qh == null) {
                throw new RuntimeException("查询记录不存在");
            }
            String inSQl = qh.getSql();
            String oldQuestion = qh.getAnswer();
            String questionWrapper = "";
            Object sql = "";
            dataSourceId = qh.getDataSourceId();
            //如果是引用操作
            if (operationEnum == OperationEnum.ref) {
                questionWrapper = "我有以下SQL: " + inSQl + "，它对应的问题是：" + oldQuestion + "，请根据前面这个SQL、问题、字段信息、表结构信息，使用其语句中的where条件作为这次SQL查询的where条件的一部分，请在原来sql和问题基础上，用相同的算法、函数和where条件，按如下新要求生成一个新SQL：" + question;
                sql = mcpClientService.produceSql4(dataSourceId, questionWrapper, "");
            } else {
                questionWrapper = "我有以下SQL: " + inSQl + "，请根据这个SQL和表结构信息按如下要求生成聚合SQL：" + question;
                processQuestion(question);
                questionWrapper = "我有以下SQL: " + inSQl + "，请根据这个SQL和表结构信息按如下要求生成聚合SQL：" + question;
                sql = mcpClientService.produceSql3(dataSourceId, questionWrapper, "");
            }
            log.info("根据操作生成的SQL: {}", questionWrapper);

            JSONObject jo = new JSONObject();
            try {
                String sql__ = ((TextContent) sql).text();
                jo = JSONObject.parseObject(sql__);
            } catch (Exception e) {
                log.error("生成SQL失败", e);
                jo.put("sql", "无法根据问题推理出sql");
                resultVO.setCode(1001);
            }
            String queryId = UUID.randomUUID().toString();
            SqlInfo sqlInfo = new SqlInfo();
            sqlInfo.setChatId(queryObject.getChatId());
            sqlInfo.setCreateTime(LocalDateTime.now());
            sqlInfo.setDataSourceId(dataSourceId);
            sqlInfo.setId(queryId);
            sqlInfo.setSql(jo.getString("sql"));
            sqlInfo.setFields(jo.getString("fields"));
            sqlInfo.setTitle(jo.getString("title"));
            resultVO.setSql(sqlInfo.getSql());
            resultVO.setSqlId(sqlInfo.getId());
            resultVO.setChatId(sqlInfo.getChatId());
            resultVO.setTitle(sqlInfo.getTitle());
            resultVO.setFields(jo.getString("fields"));

            if (operationEnum == OperationEnum.desc || operationEnum == OperationEnum.asc) {
                resultVO.setAgg("false");
            } else {
                resultVO.setAgg("true");
            }
            QueryHistory queryHistory = new QueryHistory();
            queryHistory.setQuestion(queryObject.getQuestion());
            LocalDateTime endTime = LocalDateTime.now();
            queryHistory.setBeginTime(beginTime);
            queryHistory.setEndTime(endTime);
            queryHistory.setChatId(qh.getChatId());
            queryHistory.setSql(sqlInfo.getSql());
            queryHistory.setDataSourceId(sqlInfo.getDataSourceId());
            queryHistory.setId(queryId);
            queryHistory.setTitle(sqlInfo.getTitle());
            queryHistory.setType("1");
            queryHistory.setAgg(resultVO.getAgg());
            queryHistory.setAgent("false");
            queryHistory.setFields(sqlInfo.getFields());
            queryHistory.setCode(resultVO.getCode());
            queryHistoryMapper.insert(queryHistory);
        } else {
            String wordEntryStr = "";
            UserContext userContext = ContextUtils.getUserContext();
            /** 解析词条 */

            log.info("解析出提示词为: {}", wordEntryStr);

            Object sql = mcpClientService.produceSql2(dataSourceId, queryObject.getQuestion(), wordEntryStr);
            JSONObject jo = new JSONObject();
            try {
                String sql__ = ((TextContent) sql).text();
                jo = JSONObject.parseObject(sql__);
            } catch (Exception e) {
                log.error("生成SQL失败", e);
                jo.put("sql", "无法根据问题推理出sql");
                resultVO.setCode(1001);
            }
            //com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator.getInstance().nextUUID(sql_).replace("-","");
            String queryId = UUID.randomUUID().toString();
            JSONArray fields = jo.getJSONArray("fields");
//			List<Field> list = JSON.parseArray(fields.toString(), Field.class);
            SqlInfo sqlInfo = new SqlInfo();
            sqlInfo.setChatId(queryObject.getChatId());
            sqlInfo.setCreateTime(LocalDateTime.now());
            sqlInfo.setDataSourceId(dataSourceId);
            if (fields != null) {
                sqlInfo.setFields(fields.toString());
            }
            sqlInfo.setId(queryId);
            sqlInfo.setSql(jo.getString("sql"));
            sqlInfo.setTitle(jo.getString("title"));
            resultVO.setSql(sqlInfo.getSql());
            resultVO.setSqlId(sqlInfo.getId());
            resultVO.setChatId(sqlInfo.getChatId());
            resultVO.setTitle(sqlInfo.getTitle());
            resultVO.setAgg("false");
            resultVO.setFields(sqlInfo.getFields());
            ChatHistory chatHistory = chatHistoryMapper.selectById(queryObject.getChatId());
            if (chatHistory == null) {
                chatHistory = new ChatHistory();
                chatHistory.setCreateTime(LocalDateTime.now());
                chatHistory.setId(sqlInfo.getChatId());
                chatHistory.setName(queryObject.getQuestion());
                chatHistory.setUserId(userContext.getId());
                chatHistoryMapper.insert(chatHistory);
            }
            QueryHistory queryHistory = new QueryHistory();
            queryHistory.setQuestion(queryObject.getQuestion());
            LocalDateTime endTime = LocalDateTime.now();
            queryHistory.setBeginTime(beginTime);
            queryHistory.setEndTime(endTime);
            queryHistory.setChatId(chatHistory.getId());
            queryHistory.setSql(sqlInfo.getSql());
            queryHistory.setDataSourceId(sqlInfo.getDataSourceId());
            queryHistory.setId(queryId);
            queryHistory.setTitle(sqlInfo.getTitle());
            queryHistory.setType("1");
            queryHistory.setAgg(resultVO.getAgg());
            queryHistory.setFields(sqlInfo.getFields());
            queryHistory.setAgent("false");
            queryHistory.setCode(resultVO.getCode());
            queryHistoryMapper.insert(queryHistory);
        }
        msgConsumer.accept(MsgVo.ofMsg(JacksonUtils.toJson(resultVO)));
        //sseService.send(sseEmitter, JacksonUtils.toJson(resultVO));
        tableHeatService.recordTableHeat(resultVO, dataSourceId);
        return msgConsumer;
    }

    //停止问答流程
    public void stop(String agentId) {
        agentQuery.stop(agentId);
    }

    //比较2个字符串的余弦相似度
    private static float cosin(String a, String b) {
        if (a == null || b == null) {
            return 0F;
        }
        Set<Integer> aChar = a.chars().boxed().collect(Collectors.toSet());
        Set<Integer> bChar = b.chars().boxed().collect(Collectors.toSet());

        // 统计字频
        Map<Integer, Integer> aMap = new HashMap<>();
        Map<Integer, Integer> bMap = new HashMap<>();
        for (Integer a1 : aChar) {
            aMap.put(a1, aMap.getOrDefault(a1, 0) + 1);
        }
        for (Integer b1 : bChar) {
            bMap.put(b1, bMap.getOrDefault(b1, 0) + 1);
        }

        // 向量化
        Set<Integer> union = SetUtils.union(aChar, bChar);
        int[] aVec = new int[union.size()];
        int[] bVec = new int[union.size()];
        List<Integer> collect = new ArrayList<>(union);
        for (int i = 0; i < collect.size(); i++) {
            aVec[i] = aMap.getOrDefault(collect.get(i), 0);
            bVec[i] = bMap.getOrDefault(collect.get(i), 0);
        }

        // 分别计算三个参数
        int p1 = 0;
        for (int i = 0; i < aVec.length; i++) {
            p1 += (aVec[i] * bVec[i]);
        }

        float p2 = 0f;
        for (int i : aVec) {
            p2 += (i * i);
        }
        p2 = (float) Math.sqrt(p2);

        float p3 = 0f;
        for (int i : bVec) {
            p3 += (i * i);
        }
        p3 = (float) Math.sqrt(p3);

        return ((float) p1) / (p2 * p3);
    }


    //处理问题，问题格式为 "###标题###问题内容"
    private String processQuestion(String question) {
        String str = "";
        String[] questions = question.split("###");
        if (questions.length > 1) {
            str = questions[2];
        }
        return str;
    }

    private String getWordEntry(String question, UserContext userContext) {
        String wordEntryStr = "";
        List<WordEntry> wordEntryList = wordEntryService.queryByUser(userContext.getId());

        for (WordEntry wordEntry : wordEntryList) {
            String wordEntryName = wordEntry.getName();
            float consin = cosin(question, wordEntryName);
            if (consin > 0.5) {
                String wes = "以下是我附加给你的上下文(词条)信息，请充分根据以下要求和描述信息回答问题：\n根据归类，当前问题包含次词条[" + wordEntryName + "]，它还有如下含义：";
                List<EntryTag> tagList = wordEntry.getTags();
                for (EntryTag entryTag : tagList) {
                    wes = wes + entryTag.getName() + "、";
                }
                String ruleStr = "，该词条有以下要求和描述（可能是一些提示信息或者是人设信息）：";
                List<EntryRule> entryRuleList = wordEntry.getRules();
                for (EntryRule entryRule : entryRuleList) {
                    ruleStr = ruleStr + entryRule.getContent() + "，";
                }
                wes = wes + ruleStr;
                wordEntryStr = wordEntryStr + wes + ";";
            }
        }
        return wordEntryStr;
    }

}

package com.techstar.ai.iqs.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.alibaba.fastjson.serializer.SerializerFeature;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.techstar.ai.iqs.agent.RagShareService;
import com.techstar.ai.iqs.config.RagConfig;
import com.techstar.ai.iqs.domain.dto.AllDataSourceFilterDto;
import com.techstar.ai.iqs.domain.dto.GraphVersionRecordDto;
import com.techstar.ai.iqs.domain.entity.*;
import com.techstar.ai.iqs.domain.po.DbHistoryFullGraphPo;
import com.techstar.ai.iqs.domain.vo.*;
import com.techstar.ai.iqs.dto.ChartRecommendDTO;
import com.techstar.ai.iqs.entity.FieldOperHistory;
import com.techstar.ai.iqs.entity.QueryHistory;
import com.techstar.ai.iqs.mapper.*;
import com.techstar.ai.iqs.mcp.McpClientService;
import com.techstar.ai.iqs.process.ChartRecommendProcessor;
import com.techstar.ai.iqs.process.DbDescProcessor;
import com.techstar.ai.iqs.process.DbForeignRelationProcessor;
import com.techstar.ai.iqs.process.TableDescProcessor;
import com.techstar.ai.iqs.query.sse.SseService;
import com.techstar.ai.iqs.utils.DateTimeUtils;
import com.techstar.ai.iqs.utils.SpringBeanUtils;
import com.techstar.ai.iqs.utils.TableUtils;
import com.techstar.ai.iqs.utils.TimeoutLockManager;
import com.techstar.ai.rag.api.RagClientApi;
import com.techstar.ai.rag.config.RagConnConfig;
import com.techstar.ai.rag.entity.request.ChatCompletionsRequest;
import com.techstar.ai.rag.graphic.agent.BaseAgent;
import com.techstar.ai.rag.graphic.agent.ForeignKeyAgentBuilder;
import com.techstar.ai.rag.graphic.buss.inferDb.InferDbDeploy;
import com.techstar.ai.rag.graphic.buss.inferDb.TableForeignRelation;
import com.techstar.ai.rag.graphic.buss.plan.DbSchemaDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExeSqlDeploy;
import com.techstar.ai.rag.graphic.node.NodeConfig;
import com.techstar.ai.rag.processor.IChatProcessor;
import com.techstar.ai.rag.processor.agent.StructuredObject;
import com.techstar.ai.rag.tools.db.*;
import com.techstar.ai.rag.utils.RagUtils;
import com.techstar.ai.suggest.common.jdbc.DS;
import com.techstar.ai.suggest.common.jdbc.DatasourceFetcher;
import com.techstar.itmg.dtk.dxp.context.UserContext;
import com.techstar.itmg.dtk.extend.rcontext.RContextUtil;
import com.techstar.itmg.dtk.mvc.domain.page.PageRequest;
import com.techstar.itmg.dtk.mvc.domain.page.PageResponse;
import com.techstar.itmg.dtk.runtime.bean.Context;
import com.techstar.itmg.dtk.runtime.context.ContextUtils;
import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.springframework.transaction.annotation.Propagation.REQUIRES_NEW;

/**
 * @author lilei
 * @create 2025-06-16-2025/6/16
 */
@Slf4j
@Service
@EnableScheduling
public class DatagraphService {

    @Autowired
    private RagConfig ragConfig;

    @Value("${rag.setting.model}")
    private String llmModel;

    @Value("${rag.conn.baseUrl}")
    private String ragBaseUrl;

    @Autowired
    private IqsDbLogsMapper logsMapper;

    @Autowired
    private IqsDbInfoMapper iqsDbInfoMapper;

    @Autowired
    private IqsDbTableInfoMapper iqsDbTableInfoMapper;

    @Autowired
    private IqsDbColumnInfoMapper iqsDbColumnInfoMapper;

    @Autowired
    private IqsDbForeignKeyInfoMapper iqsDbForeignKeyInfoMapper;

    @Autowired(required = false)
    private QueryHistoryMapper qqueryHistoryMapper;

    @Autowired
    private McpClientService mcpClientService;

    @Autowired
    private IFieldOperHistoryService fieldOperHistoryService;

    @Autowired
    List<McpAsyncClient> mcpAsyncClients;

    @Autowired
    private SseService sseService;

    private RagClientApi ragClientApi;

    private String chatRecommendPrompt;

    @Value("${rag.rag-service.url}")
    private String ragServiceUrl;

//    @Value("${rag.rag-service.token}")
//    private String ragServiceToken;

    @Value("${mcp.useHttp:true}")
    private boolean useHttp;

    //test:
    //  enableDoSync: false
    @Value("${test.enableDoSync:true}")
    private boolean enableDoSync;

    @Value("${spring.ai.mcp.client.sse.connections.server.url}")
    private String mcpBaseUrl;

    @Autowired
    private DatasourceFetcher datasourceFetcher;
    @Autowired
    private RContextUtil rContextUtil;

    @Autowired
    private IqsDbGraphVersionHistoryMapper historyMapper;

    @Autowired
    private IqsDbGraphVersionHistoryRecordMapper historyRecordMapper;

    ExecutorService executor = Executors.newFixedThreadPool(10);

    @Autowired
    private TimeoutLockManager timeoutLockManager;

    @Autowired
    private TableFetcherService tableFetcherService;

    private static final String GRAPH_LOCK_UPDATE_KEY = "graph_lock_update_key";

    public static final String FOREIGN_INFER_PROMPT = "你是一个数据库设计专家，擅长分析数据库 schema 并推断表之间的关系。以下是一个数据库的 schema，包含多个表的结构信息（表名、字段名、字段类型、主键等），但没有显式的外键关系定义。请根据字段名、字段类型和语义，推断可能的外键关系。\n" +
            "\n" +
            "**任务**：\n" +
            "请分析输入，输入问题是数据库多个表schema，推断表之间可能的外键关系（Foreign Key Relationships）。" +
            "外键关系通常表现为一个表的字段引用另一个表的主键或唯一键。使用字段名（例如 `xxx_id` 可能引用 `xxx.id`）、字段类型（例如 `INT` 匹配 `INT`）和语义（例如 `user_id` 可能指向 `users` 表的 `id`）进行推理。\n" +
            "\n" +
            "**输入问题格式**：\n" +
            "[{table1_schema_info},{table2_schema_info}...]\n" +
            "\n" +
            "**推理规则**：\n" +
            "1. 如果一个字段名为 `xxx_id` 或类似模式（例如 `user_id`, `order_id`），检查是否存在名为 `xxx` 的表（例如 `users`, `orders`），其主键或唯一键可能是被引用的字段。\n" +
            "2. 字段类型应匹配（例如，`INT` 字段通常引用 `INT` 主键）。\n" +
            "3. 考虑语义：字段名应反映逻辑关系（例如，`department_id` 可能指向 `departments.id`）。\n" +
            "4. 如果多个表有相似字段名，优先选择命名最匹配或语义最合理的表。\n" +
            "5. 如果推断出多对多关系，可能存在中间表（例如 `user_roles` 连接 `users` 和 `roles`）。\n" +
            "6. 如果无法确定明确的外键关系，标记为不确定或忽略。\n" +
            "\n" +
            "**输出格式**：\n" +
            "返回一个 JSON 数组，不包含任何额外描述或说明, 包含推断的外键关系，每条关系包括：\n" +
            "- table1: 源表名\n" +
            "- column1: 源表中的字段（外键）\n" +
            "- table2: 目标表名\n" +
            "- column2: 目标表中的字段（通常是主键或唯一键）\n" +
            "\n" +
            "示例输出：\n" +
            "```json\n" +
            "[\n" +
            "    {\"table1\": \"orders\", \"column1\": \"user_id\", \"table2\": \"users\", \"column2\": \"id\"},\n" +
            "    {\"table1\": \"order_items\", \"column1\": \"order_id\", \"table2\": \"orders\", \"column2\": \"id\"}\n" +
            "]";

    public static final String TABLE_INFER_PROMPT = "您是一位专业的数据库设计专家，擅长根据表名和字段名推断字段含义。请根据以下要求完成任务：\n" +
            "\n" +
            "# 任务描述\n" +
            "请分析提供的数据库表结构信息，为没有注释或注释不完整的字段生成准确、简洁的描述。\n" +
            "\n" +
            "# 输出格式要求\n" +
            "结构请按照以下JSON格式返回结果，确保每个字段都有description字段：\n" +
            "{\n" +
            "  \"table_name\": \"原表名\",\n" +
            "  \"inferred_description\": \"您对表名的推断\",\n" +
            "  \"fields\": [\n" +
            "    {\n" +
            "      \"name\": \"字段名\",\n" +
            "      \"inferred_description\": \"您推断的描述\",\n" +
            "      \"confidence\": \"您对推断结果的置信度(百分比数字)\"\n" +
            "    }\n" +
            "  ]\n" +
            "}\n" +
            "\n" +
            "# 处理原则\n" +
            "1. 对于已有注释的字段，保留原注释\n" +
            "2. 对于英文命名字段，根据单词含义和常见数据库惯例推断\n" +
            "3. 对于拼音命名字段，转换为中文含义\n" +
            "4. 对于缩写字段，尝试还原完整含义\n" +
            "5. 对推断结果标注置信度\n" +
            "\n" +
            "# 待处理的表结构\n" +
            "{table_structure_json}.";


    public static final String DB_DESC_PROMPT =
            "你是一位数据库领域专家，能基于数据库 schema 信息，准确总结其业务特点和实际用途。\n" +
                    "请严格按如下格式输出，不要复用任何范例内容，要有真实分析和归纳。\n" +
                    "\n" +
                    "数据库 ID: {dataSourceId}\n" +
                    "\n" +
                    "描述: （基于数据库类型、表数量、表名、字段名、外键、内容等推断真实的主要用途和业务场景，不少于30字，不允许复用下方任何示例的内容或结构）\n" +
                    "\n" +
                    "可解决问题:\n" +
                    "（列出能支撑的实际业务流程或场景，每条要结合 schema 信息归纳，不要泛泛而谈，不要只复述“权限管理、文件管理”等常规词条，每条都要有针对性，比如“支持项目多角色权限分级、日志行为审计、目标数据追踪、域名及证书过期监控、恶意文件检测”等。内容需结合实际字段和表。）\n" +
                    "\n" +
                    "示例1:\n" +
                    "数据库 ID: 123456\n" +
                    "描述: xx数据库用于供应链管理，20张表覆盖供应商、订单、库存、财务等核心业务。\n" +
                    "可解决问题:\n" +
                    "供应商准入与管理  \n" +
                    "采购订单全流程跟踪  \n" +
                    "库存实时监控与预警  \n" +
                    "应收应付账款核算  \n" +
                    "数据权限分级与操作审计  \n" +
                    "\n" +
                    "示例2:\n" +
                    "数据库 ID: 789012\n" +
                    "描述: xx数据库为用户画像分析，30张表涉及用户基础信息、行为日志、标签体系等，支持精细化运营。\n" +
                    "可解决问题:\n" +
                    "用户信息集中管理  \n" +
                    "多维行为日志采集  \n" +
                    "用户标签自动归类与维护  \n" +
                    "个性化营销活动数据支撑  \n" +
                    "异常行为实时告警  \n";

    public static void main(String[] args) {
        System.out.println(DB_DESC_PROMPT);
    }


    @PostConstruct
    public void init() {
        try {
            log.info("[RAG]: 初始化rag后端服务地址({})...", ragConfig.getConn().getBaseUrl());
            ragClientApi = new RagClientApi(ragConfig.getConn());

            log.info("[RAG]: 初始化RAG服务...");
            pushAllDataSource();


        } catch (Exception ex) {
            log.error("[RAG]: 初始化RAG服务异常: {}", ex.getMessage());
        }
    }

    // 每小时执行一次（整点触发，可根据需要调整 cron 表达式）
    @Scheduled(cron = "0 0 * * * ?")
    public void pushAllDataSourceScheduled() {
        try {
            pushAllDataSource();
        }catch (Exception e){
            log.error("定时推送数据源异常: {}", e.getMessage(), e);
        }
    }

    private static final ThreadPoolExecutor threadPoolExecutor = new ThreadPoolExecutor(
            Math.max(2, Runtime.getRuntime().availableProcessors() / 2),                       // 核心线程数
            Math.max(2, Runtime.getRuntime().availableProcessors() / 2),                      // 最大线程数
            600, TimeUnit.SECONDS,    // 空闲线程最大存活时间
            new LinkedBlockingQueue<>(10000), // 队列长度
            new ThreadFactory() {
                private final AtomicInteger count = new AtomicInteger(1);

                @Override
                public Thread newThread(Runnable r) {
                    return new Thread(r, "init-db-thread-" + count.getAndIncrement());
                }
            },
            new ThreadPoolExecutor.AbortPolicy()
    );


    public void initDb(IqsDbInfo req, UserContext user, SseEmitter emitter,Context context) {
        DbInfo dbInfo = new DbInfo();
        dbInfo.setId(req.getDataSourceId());
        dbInfo.setUrl(req.getUrl());
        dbInfo.setDbName(req.getName());
        dbInfo.setUsername(req.getUsername());
        dbInfo.setPassword(req.getPassword());
        dbInfo.setBussType(req.getBussType());
        dbInfo.setDescription(req.getDescription());
        dbInfo.setDbType(DatabaseType.valueOf(req.getDbType().toUpperCase()));

        initDb(dbInfo, user, emitter,context);
    }

    //查询已构建的所有数据库信息
    public List<InferDbDeploy> queryInferDbDeployList() {
        UserContext userContext = ContextUtils.getUserContext();
        List<IqsDbInfo> dbInfos = iqsDbInfoMapper.selectList(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getBuildStatus, 2)
                //.eq(IqsDbInfo::getUserId, userContext.getId())
        );
        if (CollectionUtils.isEmpty(dbInfos)) {
            return Collections.emptyList();
        }

        return dbInfos.stream().map(dbInfo -> new InferDbDeploy(dbInfo.getDataSourceId(), dbInfo.getPromptDesc())).collect(Collectors.toList());
    }

    //查询表描述信息
    public List<DbSchemaDeploy> queryDbSchemaDeployList() {
        UserContext userContext = ContextUtils.getUserContext();
        //查询数据库信息
        List<IqsDbInfo> dbInfos = iqsDbInfoMapper.selectList(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getBuildStatus, 2)
                //.eq(IqsDbInfo::getUserId, userContext.getId())
        );
        if (CollectionUtils.isEmpty(dbInfos)) {
            log.error("查询表描述信息失败: 数据源不存在或未授权");
            return Collections.emptyList();
        }

        return getDbSchemaDeploys(dbInfos);
    }

    @NotNull
    public List<DbSchemaDeploy> getDbSchemaDeploys(List<IqsDbInfo> dbInfos) {
        return dbInfos.stream().map(dbInfo -> {

            //查询表信息
            List<IqsDbTableInfo> tableInfos = iqsDbTableInfoMapper.selectList(Wrappers.<IqsDbTableInfo>lambdaQuery().eq(IqsDbTableInfo::getDbId, dbInfo.getId()));
            //key: 表名，value：表的综合描述
            Map<String, String> tableSchemas = new HashMap<>();
            for (IqsDbTableInfo tableInfo : tableInfos) {
                tableSchemas.put(tableInfo.getName(), tableInfo.getExtInfo());
            }

            //构建返回结果
            return new DbSchemaDeploy(dbInfo.getDataSourceId(), tableSchemas);
        }).collect(Collectors.toList());
    }


    //查询样例数据
    public List<ExeSqlDeploy> queryExeSqlDeployList() {
        UserContext userContext = ContextUtils.getUserContext();
        //查询数据库信息
        List<IqsDbInfo> dbInfos = iqsDbInfoMapper.selectList(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getBuildStatus, 2)
                //.eq(IqsDbInfo::getUserId, userContext.getId())
        );
        if (CollectionUtils.isEmpty(dbInfos)) {
            log.error("查询表描述信息失败: 数据源不存在或未授权");
            return Collections.emptyList();
        }

        return getExeSqlDeploys(dbInfos);
    }

    public ExeSqlDeploy queryExeSqlDeploy(String sourceId) {
        IqsDbInfo dbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                .eq(IqsDbInfo::getDataSourceId, sourceId)
        );
        if (dbInfo == null) {
            log.error("查询样例数据失败: 数据源不存在或未授权");
            return null;
        }
        return getExeSqlDeploys(Collections.singletonList(dbInfo)).get(0);
    }

    @NotNull
    public List<ExeSqlDeploy> getExeSqlDeploys(List<IqsDbInfo> dbInfos) {
        List<ExeSqlDeploy> exeSqlDeploys = new ArrayList<>();
        for (IqsDbInfo dbInfo : dbInfos) {
            //查询表信息
            DatabaseSchemaExtractor extractor = null;
            try {
                extractor = DbUtils.getExtractor(iqsDbInfoToDbConn(dbInfo));
            } catch (SQLException e) {
                log.error("查询样例数据失败: 获取数据库连接异常: dbInfo={}, error={}", JSON.toJSONString(dbInfo), e.getMessage(), e);
            }
            List<TableInfo> tableInfoList = queryTableInfos(dbInfo.getDataSourceId(), true);
            Map<String, TableInfo> tableInfoMap = tableInfoList.stream().collect(Collectors.toMap(TableInfo::getName, t -> t));

            //构建返回结果
            ExeSqlDeploy exeSqlDeploy = new ExeSqlDeploy();
            exeSqlDeploy.setSourceId(dbInfo.getDataSourceId());
            exeSqlDeploy.setExtractor(extractor);
            exeSqlDeploy.setSamples(tableInfoMap);
            exeSqlDeploys.add(exeSqlDeploy);
        }

        return exeSqlDeploys;
    }


    @Transactional
    public void initDb(DbInfo req, UserContext user, SseEmitter emitter,Context context) {
        int stageNum = 0;
        //根据用户id与数据源id查询是否存在数据库信息
        IqsDbInfo existingDbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, req.getId())
//                .eq(IqsDbInfo::getUserId, user.getId())
        );
        if (existingDbInfo == null) {
            //如果不存在，则报错
            log.error("初始化数据库失败: 数据源不存在或未授权: dbinfo={}", JSON.toJSONString(req));
            return;
        }

        //获取当前时刻的全量图信息
        DbHistoryFullGraphPo oldGraphPo = getLatestFullGraph(existingDbInfo.getId());

        //删除日志,不回滚
        removeLogs(existingDbInfo.getId());

        //第一步:获取schema信息,占总进度20
        List<TableInfo> tableInfoList = initTableInfos(req, emitter, existingDbInfo, stageNum, stageNum + 20);
        stageNum += 20;
        log.info("查询到的表信息:dbInfo={}, tableInfoList={}", JSON.toJSONString(existingDbInfo), JSON.toJSONString(tableInfoList));

        //第二步:推理数据库描述,占总进度10
        String promptDesc = queryLLmDbDesc(existingDbInfo, tableInfoList, stageNum, stageNum + 10);
        stageNum += 10;
        log.info("推理数据库描述结果: dbInfo={}, llmDbDesc={}", JSON.toJSONString(existingDbInfo), promptDesc);

        //第二步:推理表描述,占总进度30
        Map<String, TableDescResult> llmDescList = queryMdDescList(emitter, existingDbInfo, tableInfoList, stageNum, stageNum + 30,
                context.getRequest().getCredential().getUserToken().getToken());
        stageNum += 30;
        log.info("推理表描述结果: dbInfo={}, llmDescList={}", JSON.toJSONString(existingDbInfo), JSON.toJSONString(llmDescList));

        //第二步:推理外键,占总进度30
        String llmChatCore = queryAgentFkList(emitter, existingDbInfo, tableInfoList, stageNum, stageNum + 30);
        Map<String, List<ForeignKeyInfo>> foreignKeyMap = buildForeignKeyMap(emitter, existingDbInfo, llmChatCore);
        stageNum += 30;
        log.info("推理外键关系结果: dbInfo={}, llmChatCore={}", JSON.toJSONString(existingDbInfo), llmChatCore);


        //第三步:更新数据库与外键信息,占总进度10
        log.info("开始更新数据库表信息: dbInfo={}, tableInfoList={}",
                JSON.toJSONString(existingDbInfo), JSON.toJSONString(tableInfoList));
        List<IqsDbTableInfo> tableInfos = new ArrayList<>();
        for (TableInfo tableInfo : tableInfoList) {
            // 更新表信息
            IqsDbTableInfo dbTableInfo = self().updateTableInfo(tableInfo, existingDbInfo.getId(), null,null, getLlmTableDesc(llmDescList, tableInfo.getName()));
            tableInfos.add(dbTableInfo);

            // 更新列信息
            List<IqsDbColumnInfo> columnInfos = self().updateColumnInfo(tableInfo.getFields(), dbTableInfo, null, getLlmFieldDescList(llmDescList, tableInfo.getName()));
            if (columnInfos.isEmpty()) {
                log.error("更新列信息失败,列信息为空: dbTableInfo={}, tableInfo={}", JSON.toJSONString(dbTableInfo), JSON.toJSONString(tableInfo));
                sendAndLog(emitter, "更新列信息失败,列信息为空: " + tableInfo.getName(), existingDbInfo.getId(), stageNum);
                throw new RuntimeException("更新列信息失败: " + tableInfo.getName());
            }
        }

        // 更新外键信息
        for (int i = 0; i < tableInfos.size(); i++) {
            IqsDbTableInfo iqsDbTableInfo = tableInfos.get(i);

            TableInfo tableInfo = tableInfoList.stream().filter(t -> t.getName().equals(iqsDbTableInfo.getName())).findFirst().orElse(null);
            if (tableInfo == null) {
                log.warn("未找到表的信息，无法更新外键信息: dbTableInfo={}, iqsDbTableInfo={}", JSON.toJSONString(iqsDbTableInfo), JSON.toJSONString(iqsDbTableInfo));
                continue;
            }
            List<ForeignKeyInfo> relations = tableInfo.getRelations();
            //处理数据库原生的外键信息
            self().updateForeignKeyInfo(relations, iqsDbTableInfo, tableInfos, 1, null);

            //处理LLM推理的外键信息
            if (CollectionUtils.isNotEmpty(foreignKeyMap.keySet())) {
                //过滤出属于当前表且原生外键中不存在的LLM推理外键
                List<ForeignKeyInfo> llmFkFiltered = foreignKeyMap.getOrDefault(iqsDbTableInfo.getName(), new ArrayList<>()).stream().filter(fk -> relations.stream().noneMatch(r ->
                        r.getColumnName().equals(fk.getColumnName()) &&
                                r.getRefTableName().equals(fk.getRefTableName()) &&
                                r.getRefColumnName().equals(fk.getRefColumnName())
                )).toList();

                log.info("处理LLM推理的外键信息: dbTableInfo={}, tableInfo={}, llmFkFiltered={}",
                        JSON.toJSONString(iqsDbTableInfo), JSON.toJSONString(tableInfo), JSON.toJSONString(llmFkFiltered));

                if (CollectionUtils.isNotEmpty(llmFkFiltered)) {
                    self().updateForeignKeyInfo(llmFkFiltered, iqsDbTableInfo, tableInfos, 3, null);
                }

            }
            //百分比
            int currentStage = stageNum + (i + 1) * (99 - stageNum) / tableInfos.size();
            sendAndLog(emitter, "更新外键信息完成: " + iqsDbTableInfo.getName(), existingDbInfo.getId(), currentStage);
        }

        //第四步:更新数据库信息
        self().updateDbInfo(existingDbInfo, 2, promptDesc);
        sendAndLog(emitter, "更新数据库信息完成,开始同步数据...", existingDbInfo.getId(), 99);

        //生成图谱版本记录
        self().genHistoryVersion(user, existingDbInfo.getId(),oldGraphPo,1);

        doSync(existingDbInfo, true, null,false);
        sendAndLog(emitter, "数据同步完成", existingDbInfo.getId(), 100);

        sendAndLog(emitter, "数据库信息更新完成", existingDbInfo.getId(), 100);
    }

    @Transactional(rollbackFor = Exception.class)
    public void genHistoryVersion(UserContext user, Long dbInfoId,DbHistoryFullGraphPo oldGraphPo,int changeSource) {
        IqsDbGraphVersionHistory latestVersion = getLatestVersion(dbInfoId);
        if (latestVersion == null) {
            log.info("获取最新的图谱版本记录: dbId={}, latestVersion={}", dbInfoId, latestVersion);
        }else {
            log.info("获取最新的图谱版本记录: dbId={}, latestVersion={}", dbInfoId, latestVersion.getVersion());
        }
        ///**
        //     * 主键ID
        //     */
        //    private Long id;
        //
        //    /**
        //     * 数据源ID
        //     */
        //    private Long dbId;
        //
        //    /**
        //     * 版本号
        //     */
        //    private Integer version;
        //
        //    /**
        //     * 变更来源
        //     * 1:同步
        //     * 2:修改后保存
        //     */
        //    private Integer changeSource;
        //
        //    /**
        //     * 创建时间
        //     */
        //    private LocalDateTime createTime;
        //
        //    /**
        //     * 操作人
        //     */
        //    private Long userId;
        //
        //    /**
        //     * 操作人名称
        //     */
        //    private String userName;
        //
        //    /**
        //     * 完整数据库结构快照（JSON形式）
        //     */
        //    private String fullGraphJson;
        IqsDbGraphVersionHistory history = new IqsDbGraphVersionHistory();
        history.setDbId(dbInfoId);
        history.setVersion(latestVersion == null ? 1 : latestVersion.getVersion() + 1);
        history.setChangeSource(changeSource);
        history.setCreateTime(LocalDateTime.now());
        history.setUserId(user.getId());
        history.setUserName(user.getName());
        DbHistoryFullGraphPo latestFullGraph = getLatestFullGraph(dbInfoId);
        if (latestFullGraph == null) {
            throw new RuntimeException("获取最新的数据库全图失败: 数据源不存在或表信息为空");
        }
        history.setFullGraphJson(JSON.toJSONString(latestFullGraph,SerializerFeature.DisableCircularReferenceDetect));
        historyMapper.insert(history);

        //生成版本详细记录
        self().genHistoryRecord(oldGraphPo, history, latestFullGraph);

        //只保留20条最新的版本记录
        int delete = historyMapper.delete(new LambdaQueryWrapper<IqsDbGraphVersionHistory>()
                .eq(IqsDbGraphVersionHistory::getDbId, dbInfoId)
                .le(IqsDbGraphVersionHistory::getVersion, history.getVersion() - 20)
        );
        if (delete > 0) {
            log.info("删除旧的图谱版本记录成功: dbId={}, deleteCount={}", dbInfoId, delete);
        } else {
            log.info("没有需要删除的旧图谱版本记录: dbId={}", dbInfoId);
        }

        log.info("生成图谱版本记录成功: dbId={}, version={}", dbInfoId, history.getVersion());
    }

    @Transactional(rollbackFor = Exception.class)
    public void genHistoryRecord(DbHistoryFullGraphPo oldGraphPo, IqsDbGraphVersionHistory history, DbHistoryFullGraphPo latestFullGraph) {
        // 日志记录方法开始
        log.info("开始生成图谱版本对比记录: oldGraphPo={}, latestFullGraph={}", JSON.toJSONString(oldGraphPo), JSON.toJSONString(latestFullGraph));

        int order = 1;

        // 检查旧图谱是否为空
        if (oldGraphPo != null) {
            // 对比表信息
            //过滤出有外键的表
            List<IqsDbTableInfo> oldTableInfoList = oldGraphPo.getTableInfoList().stream().filter(tab -> {
                List<IqsDbForeignKeyInfo> foreignKeyInfoList = oldGraphPo.getForeignKeyInfoList();
                //有一端有外键信息就保留
                boolean hasFk = foreignKeyInfoList.stream().anyMatch(fk -> fk.getTableName().equals(tab.getName()) || fk.getRefTableName().equals(tab.getName()));
                //或者表字段inGraphState为1
                return hasFk || tab.getInGraphState() == 1;
            }).toList();
            List<IqsDbTableInfo> newTableInfoList = latestFullGraph.getTableInfoList().stream().filter(tab -> {
                List<IqsDbForeignKeyInfo> foreignKeyInfoList = oldGraphPo.getForeignKeyInfoList();
                //有一端有外键信息就保留
                boolean hasFk = foreignKeyInfoList.stream().anyMatch(fk -> fk.getTableName().equals(tab.getName()) || fk.getRefTableName().equals(tab.getName()));
                //或者表字段inGraphState为1
                return hasFk || tab.getInGraphState() == 1;
            }).toList();

            // 遍历旧表，检查是否被删除或修改
            for (IqsDbTableInfo oldTable : oldTableInfoList) {
                IqsDbTableInfo newTable = newTableInfoList.stream()
                        .filter(t -> t.getName().equals(oldTable.getName()))
                        .findFirst()
                        .orElse(null);

                if (newTable == null) {
                    // 表被删除
                    log.info("检测到表被删除: {}", oldTable.getName());
                    IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
                    record.setVersionHistoryId(history.getId());
                    record.setOrderIdx(order++);
                    record.setTypeCode(1); // 表改动
                    record.setSubTypeCode(2); // 表删除
                    record.setContent("删除 " + oldTable.getName() + " 数据表");
                    record.setTableName(oldTable.getName());
                    historyRecordMapper.insert(record);
                } else {
                    // 表描述被修改
                    //null或者""算相等
                    String oldDesc = Optional.ofNullable(oldTable.getShowDesc()).orElse("").trim();
                    String newDesc = Optional.ofNullable(newTable.getShowDesc()).orElse("").trim();
                    if (!oldDesc.equals(newDesc)) {
                        log.info("检测到表描述被修改: 表名={}, 新描述={}", oldTable.getName(), newTable.getShowDesc());
                        IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
                        record.setVersionHistoryId(history.getId());
                        record.setOrderIdx(order++);
                        record.setTypeCode(1); // 表改动
                        record.setSubTypeCode(3); // 表描述修改
                        record.setContent("数据表 " + oldTable.getName() + " 的描述变更为 " + newTable.getShowDesc());
                        record.setTableName(oldTable.getName());
                        historyRecordMapper.insert(record);
                    }

                    //todo, 先注释掉表位置修改的逻辑，后续再考虑是否需要
//                    // 表位置被修改
//                    if (!Objects.equals(oldTable.getGraphInfo(), newTable.getGraphInfo())) {
//                        log.info("检测到表位置被修改: 表名={}", oldTable.getName());
//                        IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
//                        record.setVersionHistoryId(history.getId());
//                        record.setOrderIdx(order++);
//                        record.setTypeCode(1); // 表改动
//                        record.setSubTypeCode(4); // 表位置修改
//                        record.setContent("数据表 " + oldTable.getName() + " 的位置发生变更");
//                        record.setTableName(oldTable.getName());
//                        historyRecordMapper.insert(record);
//                    }
                }
            }

            // 检查新增表
            for (IqsDbTableInfo newTable : newTableInfoList) {
                IqsDbTableInfo oldTable = oldTableInfoList.stream()
                        .filter(t -> t.getName().equals(newTable.getName()))
                        .findFirst()
                        .orElse(null);

                if (oldTable == null) {
                    log.info("检测到新增表: {}", newTable.getName());
                    IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
                    record.setVersionHistoryId(history.getId());
                    record.setOrderIdx(order++);
                    record.setTypeCode(1); // 表改动
                    record.setSubTypeCode(1); // 表新增
                    record.setContent("新增 " + newTable.getName() + " 数据表");
                    record.setTableName(newTable.getName());
                    historyRecordMapper.insert(record);
                }
            }

            // 对比列信息
            List<IqsDbColumnInfo> oldColumnInfoList = oldGraphPo.getColumnInfoList();
            List<IqsDbColumnInfo> newColumnInfoList = latestFullGraph.getColumnInfoList();

            for (IqsDbColumnInfo oldColumn : oldColumnInfoList) {
                IqsDbColumnInfo newColumn = newColumnInfoList.stream()
                        .filter(c -> c.getTableName().equals(oldColumn.getTableName()) && c.getName().equals(oldColumn.getName()))
                        .findFirst()
                        .orElse(null);

                if (newColumn == null) {
                    //todo, 先注释掉字段删除的逻辑，后续再考虑是否需要
//                    log.info("检测到字段被删除: 表名={}, 字段名={}", oldColumn.getTableName(), oldColumn.getName());
//                    IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
//                    record.setVersionHistoryId(history.getId());
//                    record.setOrderIdx(order++);
//                    record.setTypeCode(2); // 字段改动
//                    record.setSubTypeCode(2); // 字段删除
//                    record.setContent("删除 " + oldColumn.getTableName() + " 表的 " + oldColumn.getName() + " 字段");
//                    record.setTableName(oldColumn.getTableName());
//                    record.setFieldName(oldColumn.getName());
//                    historyRecordMapper.insert(record);
                } else {
                    String oldDesc = Optional.ofNullable(oldColumn.getShowDesc()).orElse("").trim();
                    String newDesc = Optional.ofNullable(newColumn.getShowDesc()).orElse("").trim();
                    if (!oldDesc.equals(newDesc)) {
                        log.info("检测到字段描述被修改: 表名={}, 字段名={}, 新描述={}", oldColumn.getTableName(), oldColumn.getName(), newColumn.getShowDesc());
                        IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
                        record.setVersionHistoryId(history.getId());
                        record.setOrderIdx(order++);
                        record.setTypeCode(2); // 字段改动
                        record.setSubTypeCode(3); // 字段描述修改
                        record.setContent("数据表 " + oldColumn.getTableName() + " 的字段 " + oldColumn.getName() + " 描述变更为 " + newColumn.getShowDesc());
                        record.setTableName(oldColumn.getTableName());
                        record.setFieldName(oldColumn.getName());
                        historyRecordMapper.insert(record);
                    }
                }
            }

            //todo, 先注释掉新增字段的逻辑，后续再考虑是否需要
            // 检查新增字段
//            for (IqsDbColumnInfo newColumn : newColumnInfoList) {
//                IqsDbColumnInfo oldColumn = oldColumnInfoList.stream()
//                        .filter(c -> c.getTableName().equals(newColumn.getTableName()) && c.getName().equals(newColumn.getName()))
//                        .findFirst()
//                        .orElse(null);
//
//                if (oldColumn == null) {
//                    log.info("检测到新增字段: 表名={}, 字段名={}", newColumn.getTableName(), newColumn.getName());
//                    IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
//                    record.setVersionHistoryId(history.getId());
//                    record.setOrderIdx(order++);
//                    record.setTypeCode(2); // 字段改动
//                    record.setSubTypeCode(1); // 字段新增
//                    record.setContent("新增 " + newColumn.getTableName() + " 表的 " + newColumn.getName() + " 字段");
//                    record.setTableName(newColumn.getTableName());
//                    record.setFieldName(newColumn.getName());
//                    historyRecordMapper.insert(record);
//                }
//            }

            // 对比外键信息
            List<IqsDbForeignKeyInfo> oldForeignKeyInfoList = oldGraphPo.getForeignKeyInfoList();
            List<IqsDbForeignKeyInfo> newForeignKeyInfoList = latestFullGraph.getForeignKeyInfoList();

            for (IqsDbForeignKeyInfo oldForeignKey : oldForeignKeyInfoList) {
                IqsDbForeignKeyInfo newForeignKey = newForeignKeyInfoList.stream()
                        .filter(fk -> fk.getTableName().equals(oldForeignKey.getTableName())
                                && fk.getColumnName().equals(oldForeignKey.getColumnName())
                                && fk.getRefTableName().equals(oldForeignKey.getRefTableName())
                                && fk.getRefColumnName().equals(oldForeignKey.getRefColumnName()))
                        .findFirst()
                        .orElse(null);

                if (newForeignKey == null) {
                    log.info("检测到外键被删除: 表名={}, 字段名={}, 引用表={}, 引用字段={}",
                            oldForeignKey.getTableName(), oldForeignKey.getColumnName(),
                            oldForeignKey.getRefTableName(), oldForeignKey.getRefColumnName());
                    IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
                    record.setVersionHistoryId(history.getId());
                    record.setOrderIdx(order++);
                    record.setTypeCode(3); // 外键改动
                    record.setSubTypeCode(2); // 外键删除
                    //删除 scores.course_id 与 courses.course_name 字段关联关系
                    record.setContent("删除 " + oldForeignKey.getTableName() + "." + oldForeignKey.getColumnName() +
                            " 与 " + oldForeignKey.getRefTableName() + "." + oldForeignKey.getRefColumnName() + " 字段关联关系");
                    record.setTableName(oldForeignKey.getTableName());
                    record.setFieldName(oldForeignKey.getColumnName());
                    record.setFkTableName(oldForeignKey.getTableName());
                    record.setFkFieldName(oldForeignKey.getColumnName());
                    record.setFkRefTableName(oldForeignKey.getRefTableName());
                    record.setFkRefFieldName(oldForeignKey.getRefColumnName());
                    historyRecordMapper.insert(record);
                }else {
                    String oldDesc = Optional.ofNullable(oldForeignKey.getShowDesc()).orElse("").trim();
                    String newDesc = Optional.ofNullable(newForeignKey.getShowDesc()).orElse("").trim();
                    if (!oldDesc.equals(newDesc)) {
                        log.info("检测到外键描述被修改: 表名={}, 字段名={}, 引用表={}, 引用字段={}, 新描述={}",
                                oldForeignKey.getTableName(), oldForeignKey.getColumnName(),
                                oldForeignKey.getRefTableName(), oldForeignKey.getRefColumnName(),
                                newForeignKey.getShowDesc());
                        IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
                        record.setVersionHistoryId(history.getId());
                        record.setOrderIdx(order++);
                        record.setTypeCode(3); // 外键改动
                        record.setSubTypeCode(3); // 外键描述修改
                        record.setContent("数据表的外键 " + oldForeignKey.getTableName() + "." + oldForeignKey.getColumnName() +
                                " -> " + oldForeignKey.getRefTableName() + "." + oldForeignKey.getRefColumnName() +
                                " 描述变更为 " + newForeignKey.getShowDesc());
                        record.setTableName(oldForeignKey.getTableName());
                        record.setFieldName(oldForeignKey.getColumnName());
                        record.setFkTableName(oldForeignKey.getTableName());
                        record.setFkFieldName(oldForeignKey.getColumnName());
                        record.setFkRefTableName(oldForeignKey.getRefTableName());
                        record.setFkRefFieldName(oldForeignKey.getRefColumnName());
                        historyRecordMapper.insert(record);
                    }
                }
            }

            // 检查新增外键
            for (IqsDbForeignKeyInfo newForeignKey : newForeignKeyInfoList) {
                IqsDbForeignKeyInfo oldForeignKey = oldForeignKeyInfoList.stream()
                        .filter(fk -> fk.getTableName().equals(newForeignKey.getTableName())
                                && fk.getColumnName().equals(newForeignKey.getColumnName())
                                && fk.getRefTableName().equals(newForeignKey.getRefTableName())
                                && fk.getRefColumnName().equals(newForeignKey.getRefColumnName()))
                        .findFirst()
                        .orElse(null);

                if (oldForeignKey == null) {
                    log.info("检测到新增外键: 表名={}, 字段名={}, 引用表={}, 引用字段={}",
                            newForeignKey.getTableName(), newForeignKey.getColumnName(),
                            newForeignKey.getRefTableName(), newForeignKey.getRefColumnName());
                    IqsDbGraphVersionHistoryRecord record = new IqsDbGraphVersionHistoryRecord();
                    record.setVersionHistoryId(history.getId());
                    record.setOrderIdx(order++);
                    record.setTypeCode(3); // 外键改动
                    record.setSubTypeCode(1); // 外键新增
                    //新增 scores.course_id 与 courses.course_id 字段关联关系
                    record.setContent("新增 " + newForeignKey.getTableName() + "." + newForeignKey.getColumnName() +
                            " 与 " + newForeignKey.getRefTableName() + "." + newForeignKey.getRefColumnName() + " 字段关联关系");
                    record.setTableName(newForeignKey.getTableName());
                    record.setFieldName(newForeignKey.getColumnName());
                    record.setFkTableName(newForeignKey.getTableName());
                    record.setFkFieldName(newForeignKey.getColumnName());
                    record.setFkRefTableName(newForeignKey.getRefTableName());
                    record.setFkRefFieldName(newForeignKey.getRefColumnName());
                    historyRecordMapper.insert(record);
                }
            }
        } else {
            log.warn("旧图谱为空，无法生成对比记录");
        }

        // 日志记录方法结束
        log.info("图谱版本对比记录生成完成: historyId={}", history.getId());
    }

    private DatagraphService self() {
        //使用 SpringBeanUtils 获取当前 DatagraphService 实例,这样调用可以使事务生效
        return SpringBeanUtils.getBean(DatagraphService.class);
    }


    ///**
    //     * 主键id
    //     */
    //    private Long id;
    //
    //    /**
    //     * 关联的结构版本ID
    //     */
    //    private Long versionHistoryId;
    //
    //    /**
    //     * 记录排序
    //     */
    //    private Integer order;
    //
    //    /**
    //     * 记录类型代码
    //     * 1:表改动
    //     * 2:字段改动
    //     * 3:外键改动
    //     */
    //    private Integer typeCode;
    //
    //    /**
    //     * 子类型代码
    //     * 1/1-表新增
    //     * 1/2-表删除
    //     * 1/3-表描述修改
    //     * 1/4-表位置修改
    //     * 2/3-字段描述修改
    //     * 3/1-外键新增
    //     * 3/2-外键删除
    //     * 3/3-外键描述修改
    //     */
    //    private Integer subTypeCode;
    //
    //    /**
    //     * 变更内容描述
    //     */
    //    private String content;
    //
    //    /**
    //     * 表名称
    //     */
    //    private String tableName;
    //
    //    /**
    //     * 字段名称
    //     */
    //    private String fieldName;
    //
    //    /**
    //     * 外键所属表名称
    //     */
    //    private String fkTableName;
    //
    //    /**
    //     * 外键所属字段名称
    //     */
    //    private String fkFieldName;
    //
    //    /**
    //     * 外键引用表名称
    //     */
    //    private String fkRefTableName;
    //
    //    /**
    //     * 外键引用字段名称
    //     */
    //    private String fkRefFieldName;

    public IqsDbGraphVersionHistory getLatestVersion(Long dbId){
        List<IqsDbGraphVersionHistory> iqsDbGraphVersionHistories = historyMapper.selectList(
                new LambdaQueryWrapper<IqsDbGraphVersionHistory>()
                        .eq(IqsDbGraphVersionHistory::getDbId, dbId)
                        .orderByDesc(IqsDbGraphVersionHistory::getVersion)
                        .last("limit 1")
        );
        if (CollectionUtils.isEmpty(iqsDbGraphVersionHistories)) {
            return null;
        }
        return iqsDbGraphVersionHistories.get(0);
    }

    public DbHistoryFullGraphPo getLatestFullGraph(Long dbId) {
        List<IqsDbInfo> iqsDbInfos = iqsDbInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbInfo>().eq(IqsDbInfo::getId, dbId)
        );
        if (CollectionUtils.isEmpty(iqsDbInfos)) {
            log.error("获取最新的数据库全图失败: 数据源不存在: dbId={}", dbId);
            return null;
        }
        IqsDbInfo dbInfo = iqsDbInfos.get(0);

        List<IqsDbTableInfo> tableInfos = iqsDbTableInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbTableInfo>().eq(IqsDbTableInfo::getDbId, dbId)
        );

        if (CollectionUtils.isEmpty(tableInfos)) {
            log.error("获取最新的数据库全图失败: 数据源表信息不存在: dbId={}", dbId);
            return null;
        }
        List<Long> tableIds = tableInfos.stream().map(IqsDbTableInfo::getId).collect(Collectors.toList());

        List<IqsDbColumnInfo> columnInfos = iqsDbColumnInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbColumnInfo>()
                        .in(IqsDbColumnInfo::getTableId, tableIds)
        );

        List<IqsDbForeignKeyInfo> foreignKeyInfos = iqsDbForeignKeyInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbForeignKeyInfo>()
                        .in(IqsDbForeignKeyInfo::getTableId, tableIds)
                        .in(IqsDbForeignKeyInfo::getRefTableId, tableIds)
        );

        DbHistoryFullGraphPo fullGraphPo = new DbHistoryFullGraphPo();
        fullGraphPo.setDbInfo(dbInfo);
        fullGraphPo.setTableInfoList(tableInfos);
        fullGraphPo.setColumnInfoList( columnInfos);
        fullGraphPo.setForeignKeyInfoList(foreignKeyInfos);

        return fullGraphPo;
    }

    public String getLlmTableDesc(Map<String, TableDescResult> llmDescList, String name) {
        if (llmDescList == null || llmDescList.isEmpty()) {
            return null;
        }
        TableDescResult tableDescResult = llmDescList.get(name);
        if (tableDescResult == null) {
            return null;
        }
        return tableDescResult.getInferredDescription();
    }

    public List<TableDescResult.FieldDesc> getLlmFieldDescList(Map<String, TableDescResult> llmDescList, String name) {
        if (llmDescList == null || llmDescList.isEmpty()) {
            return null;
        }
        TableDescResult tableDescResult = llmDescList.get(name);
        if (tableDescResult == null) {
            return null;
        }
        List<TableDescResult.FieldDesc> fieldDescList = tableDescResult.getFields();
        if (fieldDescList == null || fieldDescList.isEmpty()) {
            return null;
        }
        return fieldDescList;
    }

    @NotNull
    public Map<String, List<ForeignKeyInfo>> buildForeignKeyMap(SseEmitter emitter, IqsDbInfo existingDbInfo, String llmChatCore) {
        //[
        //    {
        //        "table1": "itmg_ddy_pwrtransfm",
        //        "column1": "st_id",
        //        "table2": "itmg_ddy_substation",
        //        "column2": "id"
        //    },
        //    {
        //        "table1": "itmg_ddy_substation_acline",
        //        "column1": "start_st_id",
        //        "table2": "itmg_ddy_substation",
        //        "column2": "id"
        //    }
        //]
        if (llmChatCore == null || llmChatCore.isEmpty()) {
            sendAndLog(emitter, "推理外键关系失败: 未能获取有效的外键关系", existingDbInfo.getId(), 40);
            throw new RuntimeException("推理外键关系失败: 未能获取有效的外键关系");
        }

        //    private String columnName;
        //    private String constraintName;
        //    private String refTableSchema;
        //    private String refTableName;
        //    private String refColumnName;
        JSONArray jsonArray = JSON.parseArray(llmChatCore);
        Map<String, List<ForeignKeyInfo>> foreignKeyMap = new HashMap<>();
        for (Object o : jsonArray) {
            JSONObject foreignKeyJson = (JSONObject) o;
            String table1 = foreignKeyJson.getString("table1");
            String column1 = foreignKeyJson.getString("column1");
            String table2 = foreignKeyJson.getString("table2");
            String column2 = foreignKeyJson.getString("column2");

            ForeignKeyInfo foreignKeyInfo = new ForeignKeyInfo();
            foreignKeyInfo.setColumnName(column1);
            foreignKeyInfo.setConstraintName(UUID.randomUUID() + "_fk_" + table1 + "_" + column1 + "_" + table2 + "_" + column2);
            foreignKeyInfo.setRefTableSchema(existingDbInfo.getName()); // 使用数据库名作为schema
            foreignKeyInfo.setRefTableName(table2);
            foreignKeyInfo.setRefColumnName(column2);

            List<ForeignKeyInfo> orDefault = foreignKeyMap.getOrDefault(table1, new ArrayList<>());
            orDefault.add(foreignKeyInfo);
            foreignKeyMap.put(table1, orDefault);
        }
        sendAndLog(emitter, "推理外键关系完成", existingDbInfo.getId(), 80);

        sendAndLog(emitter, "开始更新数据库信息...", existingDbInfo.getId(), 80);
        return foreignKeyMap;
    }

    public Map<String, TableDescResult> queryMdDescList(SseEmitter emitter, IqsDbInfo existingDbInfo, List<TableInfo> tableInfoList, int startStage, int endStage,String token) {
        sendAndLog(emitter, "开始读取数据库描述文件...", existingDbInfo.getId(), startStage);
        Map<String, TableDescResult> stringTableDescResultMap = queryMdDescList(ragServiceUrl + "/rag-service/callback/download",
                "VBI_" + existingDbInfo.getDataSourceId(), existingDbInfo.getName() + ".md", 1, existingDbInfo.getId(), startStage, endStage,token);
        sendAndLog(emitter, "读取数据库描述文件完成", existingDbInfo.getId(), endStage);
        return stringTableDescResultMap;
    }

    public Map<String, TableDescResult> queryMdDescList(String baseUrl, String knowledgeName, String fileName,
                                                        int uploadSourceType, Long dbId, int startStage, int endStage,String token) {
        // 1. 下载md内容
        String mdContent = downloadMdFileAsString(baseUrl, knowledgeName, fileName, uploadSourceType,token);

        // 2. 解析
        Map<String, TableDescResult> result = new HashMap<>();
        String[] lines = mdContent.split("\\r?\\n");

        TableDescResult currentTable = null;
        List<TableDescResult.FieldDesc> fieldList = null;
        Pattern tablePattern = Pattern.compile("### 表 (\\S+): (.+)");
        Pattern fieldPattern = Pattern.compile("- (\\S+) \\(类型: ([^,]+), ([^,]+), 描述: (.+)\\)");

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            Matcher tableMatcher = tablePattern.matcher(line);
            if (tableMatcher.find()) {
                if (currentTable != null && currentTable.getTableName() != null) {
                    currentTable.setFields(fieldList);
                    result.put(currentTable.getTableName(), currentTable);
                    sendAndLog(null, "已处理表: " + currentTable.getTableName(), dbId, startStage + (i * (endStage - startStage) / lines.length));
                }
                currentTable = new TableDescResult();
                fieldList = new ArrayList<>();
                currentTable.setTableName(tableMatcher.group(1));
                currentTable.setInferredDescription(tableMatcher.group(2));
            } else if (line.startsWith("**描述**:") && currentTable != null) {
                currentTable.setInferredDescription(line.replace("**描述**:", "").trim());
            } else if (line.startsWith("-")) {
                Matcher fieldMatcher = fieldPattern.matcher(line);
                if (fieldMatcher.find()) {
                    TableDescResult.FieldDesc fd = new TableDescResult.FieldDesc();
                    fd.setName(fieldMatcher.group(1));
                    fd.setInferredDescription(fieldMatcher.group(4));
                    fd.setConfidence(90); // 你可自行设置置信度
                    fieldList.add(fd);
                }
            }
        }
        // 最后一个表
        if (currentTable != null && currentTable.getTableName() != null) {
            currentTable.setFields(fieldList);
            result.put(currentTable.getTableName(), currentTable);
            sendAndLog(null, "已处理表: " + currentTable.getTableName(), dbId, startStage + (lines.length * (endStage - startStage) / lines.length));
        }

        if (result.isEmpty()) {
            log.warn("未获取到有效的md文件内容, dbId={}, startStage={}", dbId, startStage);
            sendAndLog(null, "未获取到数据库描述文件内容,不进行数据库描述处理", dbId, startStage);
        }

        return result;
    }

    public String downloadMdFileAsString(String baseUrl, String knowledgeName, String fileName, int uploadSourceType,String token) {
        RestTemplate restTemplate = new RestTemplate();
        String url = baseUrl;

        Map<String, Object> body = new HashMap<>();
        body.put("knowledgeName", knowledgeName);
        body.put("fileName", fileName);
        body.put("uploadSourceType", uploadSourceType);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        //header添加authentication token

        headers.set("Authorization", token);
        HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(body, headers);

        log.info("开始下载MD文件: url={}, body={}", url, JSON.toJSONString(body));

        ResponseEntity<byte[]> response = restTemplate.exchange(url, HttpMethod.POST, requestEntity, byte[].class);

        log.info("下载MD文件完成: 状态码={}, 文件大小={} bytes", response.getStatusCode(), response.getBody() != null ? response.getBody().length : 0);
        log.info("下载MD文件内容: {}", new String(response.getBody(), StandardCharsets.UTF_8));

        if (response.getStatusCode() == HttpStatus.OK) {
            return new String(response.getBody(), StandardCharsets.UTF_8);
        }
        throw new RuntimeException("下载失败, 状态码:" + response.getStatusCode());
    }

    public Map<String, TableDescResult> queryLlmDescList(SseEmitter emitter, IqsDbInfo existingDbInfo, List<TableInfo> tableInfoList, int startStage, int endStage) {
        List<ChatCompletionsRequest> requests = new ArrayList<>();
        sendAndLog(emitter, "开始推理数据库描述...", existingDbInfo.getId(), startStage);
        TableDescProcessor processor = new TableDescProcessor(tableInfoList.size(), new Consumer<TableDescProcessor.StageInfo>() {
            @Override
            public void accept(TableDescProcessor.StageInfo stageInfo) {
                //返回出来的是按照TableDescProcessor的总进度的百分比
                sendAndLog(emitter, stageInfo.getMessage(), existingDbInfo.getId(), stageInfo.getStage() * (endStage - startStage) / 100 + startStage);
                log.info("当前阶段: {}, 消息: {}", stageInfo.getStage(), stageInfo.getMessage());
            }
        });
        for (TableInfo tableInfo : tableInfoList) {
            // 为每个表创建一个请求
            String tableJson = TableUtils.TableToJsonString(tableInfo);
            ChatCompletionsRequest request = RagUtils.createChatRequest(ragConfig.getSetting(), TABLE_INFER_PROMPT, tableJson, true);
            requests.add(request);
        }
        String callLLMChatCore = batchCallLLMChatCore(requests, processor);

        JSONArray jsonArray = JSONArray.parseArray(callLLMChatCore);
        List<TableDescResult> tableDescResults = (List<TableDescResult>) jsonArray.stream().map(str -> {
            TableDescResult tableDescResult = JSON.parseObject(str.toString(), TableDescResult.class);
            return tableDescResult;
        }).collect(Collectors.toList());

        return tableDescResults.stream().collect(Collectors.toMap(
                TableDescResult::getTableName,
                tableDescResult -> tableDescResult,
                (existing, replacement) -> existing // 如果有重复的表名，保留第一个
        ));
    }

    public void pushAllDataSource() {
        UserContext user = ContextUtils.getUserContext();
        //查找所有状态为2的数据库信息
        List<IqsDbInfo> dbInfoList = iqsDbInfoMapper.selectList(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getBuildStatus, 2)
//                .eq(IqsDbInfo::getUserId, user.getId())
        );
        if (CollectionUtils.isEmpty(dbInfoList)) {
            log.info("没有需要推送的数据源信息");
            return;
        }
        dbInfoList.forEach(dbInfo -> {
            try {
                doSync(dbInfo, true, null,true);
            } catch (Exception e) {
                log.error("推送数据源信息失败: dbInfo={}, error={}", JSON.toJSONString(dbInfo), e.getMessage(), e);
            }
        });
    }

    public List<TableInfo> queryTableInfos(String dataSourceId, boolean isBuildData) {
        UserContext userContext = ContextUtils.getUserContext();
        IqsDbInfo iqsDbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, dataSourceId)
                //.eq(IqsDbInfo::getUserId, userContext.getId())
        );
        List<IqsDbTableInfo> tablePoList = this.iqsDbTableInfoMapper.selectList(Wrappers.lambdaQuery(IqsDbTableInfo.class)
                .eq(IqsDbTableInfo::getDbId, iqsDbInfo.getId()));

        return getTableInfos(iqsDbInfo, tablePoList, isBuildData);
    }

    public List<TableInfo> getTableInfos(IqsDbInfo iqsDbInfo, List<IqsDbTableInfo> tablePoList, boolean isBuildData) {
        List<TableInfo> tableInfoList = new ArrayList<>();

        tablePoList.forEach(tb -> {
            //    protected String dataSourceId;
            //    protected String dataSourceName;
            //    protected String dataSourceType;
            //    protected String name;
            //    protected List<ColumnInfo> fields = new ArrayList();
            //    protected List<List<String>> data;
            //    protected List<ForeignKeyInfo> relations = new ArrayList();
            //    protected String description;
            //    protected String fkDescription;
            //    protected String alias;
            TableInfo tableInfo1 = JSON.parseObject(tb.getExtInfo(), TableInfo.class);
            tableInfo1.setDescription(getSyncTableDesc(tb));

            //处理fields
            List<ColumnInfo> fields = tableInfo1.getFields();
            List<IqsDbColumnInfo> columns = this.iqsDbColumnInfoMapper.selectList(Wrappers.lambdaQuery(IqsDbColumnInfo.class)
                    .eq(IqsDbColumnInfo::getTableId, tb.getId()));
            fields.forEach(field -> field.setDescription(
                    columns.stream().filter(c -> c.getName().equals(field.getName()))
                            .findFirst().map(DatagraphService::getSyncFieldDesc).orElse(null)
            ));

            //处理relations
            List<IqsDbForeignKeyInfo> foreignKeyInfos = this.iqsDbForeignKeyInfoMapper.selectList(Wrappers.lambdaQuery(IqsDbForeignKeyInfo.class)
                    .eq(IqsDbForeignKeyInfo::getTableId, tb.getId()));
            List<ForeignKeyInfo> relations = foreignKeyInfos.stream().map(fk -> {
                //    private String columnName;
                //    private String constraintName;
                //    private String refTableSchema;
                //    private String refTableName;
                //    private String refColumnName;
                ForeignKeyInfo foreignKeyInfo = new ForeignKeyInfo();
                foreignKeyInfo.setColumnName(fk.getColumnName());
                foreignKeyInfo.setConstraintName(fk.getConstraintName());
                foreignKeyInfo.setRefTableSchema(iqsDbInfo.getName());
                foreignKeyInfo.setRefTableName(fk.getRefTableName());
                foreignKeyInfo.setRefColumnName(fk.getRefColumnName());
                return foreignKeyInfo;
            }).toList();
            tableInfo1.setRelations(relations);

            //处理fkDescription
            tableInfo1.setFkDescription(generateForeignKeyDescription(tableInfo1.getName(), relations, iqsDbInfo.getDataSourceId()));

            //处理data
            if (isBuildData) {
                tableInfo1.setData(JSON.parseArray(tb.getRecordInfo()));
            }

            tableInfoList.add(tableInfo1);
        });

        return tableInfoList;
    }

    public String queryLLmDbDesc(String dataSourceId, int startStage, int endStage) {
        IqsDbInfo iqsDbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, dataSourceId)
//                .eq(IqsDbInfo::getUserId, ContextUtils.getUserContext().getId())
        );
        if (iqsDbInfo == null) {
            log.error("查询数据库信息失败: 数据源不存在: dataSourceId={}", dataSourceId);
            throw new IllegalArgumentException("查询数据库信息失败: 数据源不存在: " + dataSourceId);
        }
        List<TableInfo> tableInfoList = queryTableInfos(dataSourceId, false);

        return queryLLmDbDesc(iqsDbInfo, tableInfoList, startStage, endStage);
    }

    public String queryLLmDbDesc(IqsDbInfo iqsDbInfo, List<TableInfo> tableInfoList, int startStage, int endStage) {
        iqsDbInfo.setPromptDesc(null);
        List<TableInfo> clearDataList = copyClearDataList(tableInfoList);
        JSONObject dbInfoJson = new JSONObject();
        dbInfoJson.put("dbInfo", iqsDbInfo);
        dbInfoJson.put("tableInfoList", clearDataList);

        sendAndLog(null, "开始推理数据库描述...", iqsDbInfo.getId(), startStage);
        ChatCompletionsRequest request = RagUtils.createChatRequest(ragConfig.getSetting(), DB_DESC_PROMPT, dbInfoJson.toJSONString(), true);
        DbDescProcessor processor = new DbDescProcessor();

        String callLLMChatCore = callLLMChatCore(request, processor);

        sendAndLog(null, "推理数据库描述完成", iqsDbInfo.getId(), endStage);

        return callLLMChatCore;
    }

    @NotNull
    public List<TableInfo> copyClearDataList(List<TableInfo> tableInfoList) {
        List<TableInfo> clearDataList = JSONArray.parseArray(JSON.toJSONString(tableInfoList), TableInfo.class);
        clearDataList.forEach(tableInfo -> {
            // 清除数据
            tableInfo.setData(null);
        });
        return clearDataList;
    }


    public List<IqsDbGraphVersionHistory> graphVersionList(String dataSourceId, String keyword) {
        // 创建日志记录器

        // 记录方法开始日志
        log.info("开始执行 graphVersionList 方法, 参数 dataSourceId: {}, keyword: {}", dataSourceId, keyword);
        long startTime = System.currentTimeMillis();

        // 第一步：根据数据源ID查询数据库信息
        List<IqsDbInfo> iqsDbInfos = iqsDbInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, dataSourceId)
        );

        // 如果未找到数据库信息，记录警告日志并返回空列表
        if (CollectionUtils.isEmpty(iqsDbInfos)) {
            log.warn("未找到对应的数据源信息, dataSourceId: {}", dataSourceId);
            return Collections.emptyList();
        }

        //耗时1
        log.info("[graphVersionList] 查询数据库信息耗时: {} ms", System.currentTimeMillis() - startTime);
        startTime = System.currentTimeMillis();

        IqsDbInfo existingDbInfo = iqsDbInfos.get(0);

        // 第二步：查询版本历史信息
        List<IqsDbGraphVersionHistory> iqsDbGraphVersionHistories = historyMapper.selectList(
                new LambdaQueryWrapper<IqsDbGraphVersionHistory>()
                        .select(
                                IqsDbGraphVersionHistory::getId,
                                IqsDbGraphVersionHistory::getDbId,
                                IqsDbGraphVersionHistory::getVersion,
                                IqsDbGraphVersionHistory::getChangeSource,
                                IqsDbGraphVersionHistory::getCreateTime,
                                IqsDbGraphVersionHistory::getUserId,
                                IqsDbGraphVersionHistory::getUserName
                        )
                        .eq(IqsDbGraphVersionHistory::getDbId, existingDbInfo.getId())
        );

        // 如果未找到版本历史信息，记录警告日志并返回空列表
        if (CollectionUtils.isEmpty(iqsDbGraphVersionHistories)) {
            log.warn("未找到版本历史信息, 数据库ID: {}", existingDbInfo.getId());
            return Collections.emptyList();
        }

        // 耗时2
        log.info("[graphVersionList] 查询版本历史信息耗时: {} ms", System.currentTimeMillis() - startTime);
        startTime = System.currentTimeMillis();

        List<Long> historyIds = iqsDbGraphVersionHistories.stream()
                .map(IqsDbGraphVersionHistory::getId)
                .toList();

        if (StringUtils.isNotBlank(keyword)) {
            // 第三步：根据关键字查询版本历史记录

            LambdaQueryWrapper<IqsDbGraphVersionHistoryRecord> wrapper = new LambdaQueryWrapper<IqsDbGraphVersionHistoryRecord>()
                    .in(IqsDbGraphVersionHistoryRecord::getVersionHistoryId, historyIds);

            wrapper.like(IqsDbGraphVersionHistoryRecord::getContent, keyword);

            List<IqsDbGraphVersionHistoryRecord> iqsDbGraphVersionHistoryRecords = historyRecordMapper.selectList(wrapper);

            // 如果未找到版本历史记录，记录警告日志并返回空列表
            if (CollectionUtils.isEmpty(iqsDbGraphVersionHistoryRecords)) {
                log.warn("未找到匹配的版本历史记录, 关键字: {}", keyword);
                return Collections.emptyList();
            }

            // 耗时3
            log.info("[graphVersionList] 查询版本历史记录耗时: {} ms", System.currentTimeMillis() - startTime);
            startTime = System.currentTimeMillis();

            historyIds = iqsDbGraphVersionHistoryRecords.stream()
                    .map(IqsDbGraphVersionHistoryRecord::getVersionHistoryId)
                    .distinct()
                    .toList();
        }

        // 第四步：过滤并返回版本历史信息
        List<IqsDbGraphVersionHistory> filteredHistories = historyMapper.selectList(
                new LambdaQueryWrapper<IqsDbGraphVersionHistory>()
                        .select(
                            IqsDbGraphVersionHistory::getId,
                            IqsDbGraphVersionHistory::getDbId,
                            IqsDbGraphVersionHistory::getVersion,
                            IqsDbGraphVersionHistory::getChangeSource,
                            IqsDbGraphVersionHistory::getCreateTime,
                            IqsDbGraphVersionHistory::getUserId,
                            IqsDbGraphVersionHistory::getUserName
                        )
                        .in(IqsDbGraphVersionHistory::getId, historyIds)
                        .orderByDesc(IqsDbGraphVersionHistory::getVersion)
        );

        //耗时4
        log.info("[graphVersionList] 过滤版本历史信息耗时: {} ms", System.currentTimeMillis() - startTime);

        // 记录方法结束日志
        log.info("成功检索到 {} 条版本历史信息, dataSourceId: {}", filteredHistories.size(), dataSourceId);
        return filteredHistories;
    }


    public PageResponse graphVersionDetail(PageRequest<GraphVersionRecordDto> page) {
        // 检查输入参数是否为空
        if (page == null || page.getParams() == null) {
            log.error("查询参数不能为空");
            throw new IllegalArgumentException("查询参数不能为空");
        }

        GraphVersionRecordDto params = page.getParams();

        // 检查数据源ID是否为空
        if (StringUtils.isBlank(params.getDataSourceId())) {
            log.error("数据源ID不能为空");
            throw new IllegalArgumentException("数据源ID不能为空");
        }

        // 检查版本号是否为空
        if (params.getVersion() == null) {
            log.error("版本号不能为空");
            throw new IllegalArgumentException("版本号不能为空");
        }

        // 查询数据库信息
        List<IqsDbInfo> iqsDbInfos = iqsDbInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, params.getDataSourceId())
        );

        if (CollectionUtils.isEmpty(iqsDbInfos)) {
            log.error("未找到对应的数据源信息, dataSourceId: {}", params.getDataSourceId());
            throw new IllegalArgumentException("未找到对应的数据源信息: " + params.getDataSourceId());
        }

        IqsDbInfo existingDbInfo = iqsDbInfos.get(0);

        // 查询版本历史信息
        IqsDbGraphVersionHistory history = historyMapper.selectOne(
                new LambdaQueryWrapper<IqsDbGraphVersionHistory>()
                        .eq(IqsDbGraphVersionHistory::getDbId, existingDbInfo.getId())
                        .eq(IqsDbGraphVersionHistory::getVersion, params.getVersion())
        );

        if (history == null) {
            log.error("未找到对应的版本历史信息, version: {}", params.getVersion());
            throw new IllegalArgumentException("未找到对应的版本历史信息: " + params.getVersion());
        }

        // 查询记录总数
        long total = historyRecordMapper.selectCount(
                new LambdaQueryWrapper<IqsDbGraphVersionHistoryRecord>()
                        .eq(IqsDbGraphVersionHistoryRecord::getVersionHistoryId, history.getId())
        );

        // 初始化分页响应对象
        PageResponse<GraphVersionRecordVo> pageResponse = new PageResponse<>();
        List<IqsDbGraphVersionHistoryRecord> records;

        // 根据是否启用分页查询记录
        if (Boolean.TRUE.equals(params.getEnablePage())) {
            int start = (page.getPage() - 1) * page.getSize();
            records = historyRecordMapper.selectList(
                    new LambdaQueryWrapper<IqsDbGraphVersionHistoryRecord>()
                            .eq(IqsDbGraphVersionHistoryRecord::getVersionHistoryId, history.getId())
                            .orderByAsc(IqsDbGraphVersionHistoryRecord::getOrderIdx)
                            .last("LIMIT " + start + "," + page.getSize())
            );
        } else {
            records = historyRecordMapper.selectList(
                    new LambdaQueryWrapper<IqsDbGraphVersionHistoryRecord>()
                            .eq(IqsDbGraphVersionHistoryRecord::getVersionHistoryId, history.getId())
                            .orderByAsc(IqsDbGraphVersionHistoryRecord::getOrderIdx)
            );
        }

        // 转换记录为VO对象
        List<GraphVersionRecordVo> graphVersionRecordVos = records.stream().map(record -> {
            GraphVersionRecordVo vo = new GraphVersionRecordVo();
            BeanUtils.copyProperties(record, vo);
            vo.setTypeComment(switch (record.getTypeCode()) {
                case 1 -> "表";
                case 2 -> "字段";
                case 3 -> "外键";
                default -> {
                    log.warn("未知的类型代码: {}", record.getTypeCode());
                    throw new IllegalArgumentException("未知的类型代码: " + record.getTypeCode());
                }
            });
            return vo;
        }).toList();

        // 设置分页响应数据
        pageResponse.setSize(page.getSize());
        pageResponse.setCurrentPage(page.getPage());
        pageResponse.setTotalPages((int) Math.ceil((double) total / page.getSize()));
        pageResponse.setTotalElements((int) total);
        pageResponse.setContent(graphVersionRecordVos);

        // 记录方法结束日志
        log.info("成功查询版本详情, dataSourceId: {}, version: {}, totalRecords: {}", params.getDataSourceId(), params.getVersion(), total);

        return pageResponse;
    }

    public GraphVersionCompareVo graphVersionCompare(String dataSourceId, Integer newVersion, Integer oldVersion) {
        // 日志记录方法开始
        log.info("开始执行 graphVersionCompare 方法, 参数 dataSourceId: {}, newVersion: {}, oldVersion: {}", dataSourceId, newVersion, oldVersion);
        long startTime = System.currentTimeMillis();

        // 检查数据源ID是否为空
        if (StringUtils.isBlank(dataSourceId)) {
            log.error("数据源ID不能为空");
            throw new IllegalArgumentException("数据源ID不能为空");
        }

        // 检查版本号是否为空
        if (newVersion == null || oldVersion == null) {
            log.error("版本号不能为空");
            throw new IllegalArgumentException("版本号不能为空");
        }

        // 查询数据库信息
        IqsDbInfo existingDbInfo = iqsDbInfoMapper.selectOne(
                new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, dataSourceId)
        );
        if (existingDbInfo == null) {
            log.error("查询数据库信息失败: 数据源不存在: dataSourceId={}", dataSourceId);
            throw new IllegalArgumentException("查询数据库信息失败: 数据源不存在: " + dataSourceId);
        }

        //耗时1
        log.info("[graphVersionCompare] 耗时1, time: {} ms", System.currentTimeMillis() - startTime);
        startTime = System.currentTimeMillis();

        // 查询新旧版本的数据库信息
        IqsDbInfoVO newDbInfoVO = self().graphById(dataSourceId, newVersion);
        // 耗时2
        log.info("[graphVersionCompare] 耗时2, time: {} ms", System.currentTimeMillis() - startTime);
        startTime = System.currentTimeMillis();

        IqsDbInfoVO oldDbInfoVO = self().graphById(dataSourceId, oldVersion);
        // 耗时3
        log.info("[graphVersionCompare] 耗时3, time: {} ms", System.currentTimeMillis() - startTime);
        startTime = System.currentTimeMillis();

        // 查询新旧版本的历史记录
        IqsDbGraphVersionHistory newHistory = historyMapper.selectOne(
                new LambdaQueryWrapper<IqsDbGraphVersionHistory>()
                        .eq(IqsDbGraphVersionHistory::getDbId, existingDbInfo.getId())
                        .eq(IqsDbGraphVersionHistory::getVersion, newVersion)
        );
        if (newHistory == null) {
            log.error("查询新版本历史信息失败: 未找到对应的版本信息: dataSourceId={}, version={}", dataSourceId, newVersion);
            throw new IllegalArgumentException("查询新版本历史信息失败: 未找到对应的版本信息: " + dataSourceId + ", version=" + newVersion);
        }

        // 耗时4
        log.info("[graphVersionCompare] 耗时4, time: {} ms", System.currentTimeMillis() - startTime);
        startTime = System.currentTimeMillis();

        IqsDbGraphVersionHistory oldHistory = historyMapper.selectOne(
                new LambdaQueryWrapper<IqsDbGraphVersionHistory>()
                        .eq(IqsDbGraphVersionHistory::getDbId, existingDbInfo.getId())
                        .eq(IqsDbGraphVersionHistory::getVersion, oldVersion)
        );
        if (oldHistory == null) {
            log.error("查询旧版本历史信息失败: 未找到对应的版本信息: dataSourceId={}, version={}", dataSourceId, oldVersion);
            throw new IllegalArgumentException("查询旧版本历史信息失败: 未找到对应的版本信息: " + dataSourceId + ", version=" + oldVersion);
        }

        // 耗时5
        log.info("[graphVersionCompare] 耗时5, time: {} ms", System.currentTimeMillis() - startTime);

        // 查询新版本的变更记录
        List<IqsDbGraphVersionHistoryRecord> newRecordList = historyRecordMapper.selectList(
                new LambdaQueryWrapper<IqsDbGraphVersionHistoryRecord>()
                        .eq(IqsDbGraphVersionHistoryRecord::getVersionHistoryId, newHistory.getId())
        );

        // 耗时6
        log.info("[graphVersionCompare] 耗时6, time: {} ms", System.currentTimeMillis() - startTime);
        startTime = System.currentTimeMillis();

        // 构建变更详情列表
        List<GraphVersionCompareDetailVo> detailVoList = new ArrayList<>();
        for (IqsDbGraphVersionHistoryRecord record : newRecordList) {
            GraphVersionCompareDetailVo detailVo = new GraphVersionCompareDetailVo();
            BeanUtils.copyProperties(record, detailVo);

            // 根据记录类型构建变更详情
            if (record.getTypeCode().equals(1) || record.getTypeCode().equals(2)) {
                // 表改动或字段改动
                GraphVersionTableChangeVo tableChangeVo = new GraphVersionTableChangeVo();
                int changeType = switch (record.getSubTypeCode()) {
                    case 1 -> 1; // 表新增
                    case 2 -> 2; // 表删除
                    case 3 -> 3; // 表描述修改
                    default -> -1;
                };
                tableChangeVo.setChangeType(changeType);
                tableChangeVo.setTableName(record.getTableName());
                detailVo.setTableChange(tableChangeVo);
            } else if (record.getTypeCode().equals(3)) {
                // 外键改动
                GraphVersionFkChangeVo foreignKeyChangeVo = new GraphVersionFkChangeVo();
                int changeType = switch (record.getSubTypeCode()) {
                    case 1 -> 1; // 外键新增
                    case 2 -> 2; // 外键删除
                    case 3 -> 3; // 外键描述修改
                    default -> -1;
                };
                foreignKeyChangeVo.setChangeType(changeType);
                foreignKeyChangeVo.setFkTableName(record.getTableName());
                foreignKeyChangeVo.setFkFieldName(record.getFkFieldName());
                foreignKeyChangeVo.setFkRefTableName(record.getFkRefTableName());
                foreignKeyChangeVo.setFkRefFieldName(record.getFkRefFieldName());
                detailVo.setFkChange(foreignKeyChangeVo);
            }

            detailVoList.add(detailVo);
        }

        // 构建最终返回对象
        GraphVersionCompareVo compareVo = new GraphVersionCompareVo();
        compareVo.setNewGraphInfo(newDbInfoVO);
        compareVo.setOldGraphInfo(oldDbInfoVO);
        compareVo.setChangeInfoList(detailVoList);

        // 日志记录方法结束
        log.info("graphVersionCompare 方法执行完成, dataSourceId: {}, newVersion: {}, oldVersion: {}", dataSourceId, newVersion, oldVersion);

        return compareVo;
    }

    //{
    //    "table_name": "chengdu_school_class_info",
    //    "inferred_description": "成都学校班级信息表",
    //    "fields": [
    //        {
    //            "name": "class_id",
    //            "inferred_description": "班级ID，唯一标识一个班级",
    //            "confidence": 95
    //        }
    //    ]
    //}
    @Data
    public static class TableDescResult {
        private String tableName;
        private String inferredDescription;
        private List<FieldDesc> fields;

        @Data
        static class FieldDesc {
            private String name;
            private String inferredDescription;
            private Integer confidence; // 置信度百分比
        }
    }

    public String queryLlmFkList(SseEmitter emitter, IqsDbInfo existingDbInfo, List<TableInfo> tableInfoList, int startStage, int endStage) {
        String tablesJson = TableUtils.TablesToJsonString(tableInfoList);

        sendAndLog(emitter, "开始推理外键关系...", existingDbInfo.getId(), startStage);
        DbForeignRelationProcessor processor = new DbForeignRelationProcessor();
        ChatCompletionsRequest request = RagUtils.createChatRequest(ragConfig.getSetting(), FOREIGN_INFER_PROMPT, tablesJson, true);
        String llmChatCore = callLLMChatCore(request, processor);
        return llmChatCore;
    }

    public String queryAgentFkList(SseEmitter emitter, IqsDbInfo existingDbInfo, List<TableInfo> tableInfoList, int startStage, int endStage) {
        sendAndLog(emitter, "开始推理外键关系...", existingDbInfo.getId(), startStage);
        NodeConfig nodeConfig = new NodeConfig();
        RagConnConfig conn = new RagConnConfig(ragBaseUrl);
        RagClientApi ragClientApi = new RagClientApi(conn);
        nodeConfig.setEngine(new RagShareService(ragClientApi));
        nodeConfig.setLlmModelName(llmModel);
        nodeConfig.setMsgConsumer(new Consumer<String>() {
            @Override
            public void accept(String s) {

            }
        });

        Map<String, String> tableSchemas = new HashMap<>();
        for (TableInfo tableInfo : tableInfoList) {
            tableSchemas.put(tableInfo.getName(), JSON.toJSONString(tableInfo, SerializerFeature.DisableCircularReferenceDetect));
        }
        DbSchemaDeploy dbSchemaDeploy = new DbSchemaDeploy(existingDbInfo.getDataSourceId(), tableSchemas);


        //查询表信息
        DatabaseSchemaExtractor extractor = null;
        try {
            extractor = DbUtils.getExtractor(iqsDbInfoToDbConn(existingDbInfo));
        } catch (SQLException e) {
            log.error("查询样例数据失败: 获取数据库连接异常: dbInfo={}, error={}", JSON.toJSONString(existingDbInfo), e.getMessage(), e);
        }
        Map<String, TableInfo> tableInfoMap = tableInfoList.stream().collect(Collectors.toMap(TableInfo::getName, t -> t));

        //构建返回结果
        ExeSqlDeploy exeSqlDeploy = new ExeSqlDeploy();
        exeSqlDeploy.setSourceId(existingDbInfo.getDataSourceId());
        exeSqlDeploy.setExtractor(extractor);
        exeSqlDeploy.setSamples(tableInfoMap);

        try {
            ForeignKeyAgentBuilder builder = new ForeignKeyAgentBuilder(nodeConfig, dbSchemaDeploy, exeSqlDeploy);
            BaseAgent agent = builder.build();
            StructuredObject structuredObject = agent.run("请帮我推理外键");
            List<TableForeignRelation> relations = (List<TableForeignRelation>) structuredObject.getValue();

            return JSON.toJSONString(relations);
        } catch (Exception e) {
            log.error("推理外键关系失败: {}", e.getMessage(), e);
            sendAndLog(emitter, "推理外键关系失败: " + e.getMessage(), existingDbInfo.getId(), startStage);
            throw new RuntimeException("推理外键关系失败", e);
        }

    }


    public List<TableInfo> initTableInfos(DbInfo req, SseEmitter emitter, IqsDbInfo existingDbInfo, int startStage, int endStage) {
        DbInitHandler dbInitHandler = new DbInitHandler(req,
                stageInfo -> sendAndLog(null, stageInfo.getMessage(), existingDbInfo.getId(), stageInfo.getStage() * endStage / 100),
                10,true,100,100,true,
                true,List.of("itmg_")
        );
        List<TableInfo> tableInfoList;
        try {
            tableInfoList = dbInitHandler.queryTableInfos();
        } catch (SQLException e) {
            sendAndLog(emitter, "查询数据库表信息失败: " + e.getMessage(), existingDbInfo.getId(), 0);
            throw new RuntimeException("查询数据库表信息失败", e);
        }
        return tableInfoList;
    }

    public String batchCallLLMChatCore(List<ChatCompletionsRequest> requests, IChatProcessor processor) {
        StringBuilder dataBuffer = new StringBuilder();
        StringBuilder stageBuffer = new StringBuilder();


        int keepBufferSize = -1;
        if (processor != null)
            keepBufferSize = processor.keepBufferSize();
        int finalKeepBufferSize = keepBufferSize;

        Consumer<String> chatResponseHandler = jsonChunk -> {
            try {
                // 解析JSON并提取content
                String content = extractChatFromJson(jsonChunk);
                if (content != null && !content.isEmpty()) {
                    dataBuffer.append(content);
                    stageBuffer.append(content);

                    // 缓冲区超过一定大小则裁剪
                    if (finalKeepBufferSize > 0 && dataBuffer.length() > (finalKeepBufferSize * 2)) {
                        dataBuffer.delete(0, dataBuffer.length() - finalKeepBufferSize);
                    }
                }
            } catch (Exception e) {
                log.error("获取Chat数据chunk时异常: {}", e.getMessage());
                if (processor != null)
                    processor.processException(e);
            }
        };


        try {
            String result = "";
            for (int idx = 0; idx < requests.size(); idx++) {
                ChatCompletionsRequest request = requests.get(idx);
                ragClientApi.chatCompletions(request, chatResponseHandler);
                if (processor != null) {
                    if (idx < requests.size() - 1) {
                        result = processor.processStage(stageBuffer);
                        stageBuffer.setLength(0);
                    } else {
                        processor.processStage(stageBuffer);
                        result = processor.processCompletion(dataBuffer);
                    }

                    log.info("[batchCallLLMChatCore]: 调用结束.");
                }
            }
            return result;

        } catch (Exception e) {
            log.error("[batchCallLLMChatCore]: 调用失败: {}", e.getMessage(), e);
            throw new RuntimeException("处理batchCallLLMChatCore时异常", e);
        }

    }

    public String callLLMChatCore(ChatCompletionsRequest request, IChatProcessor processor) {
        if (processor == null) {
            throw new IllegalArgumentException("处理器不能为空");
        }
        StringBuilder dataBuffer = new StringBuilder();
        int keepBufferSize = -1;
        keepBufferSize = processor.keepBufferSize();
        int finalKeepBufferSize = keepBufferSize;

        Consumer<String> chatResponseHandler = jsonChunk -> {
            try {
                // 解析JSON并提取content
                String content = extractChatFromJson(jsonChunk);
                if (content != null && !content.isEmpty()) {
                    dataBuffer.append(content);

                    // 缓冲区超过一定大小则裁剪
                    if (finalKeepBufferSize > 0 && dataBuffer.length() > (finalKeepBufferSize * 2)) {
                        dataBuffer.delete(0, dataBuffer.length() - finalKeepBufferSize);
                    }
                }

            } catch (Exception e) {
                log.error("获取Chat数据chunk时异常: {}", e.getMessage(), e);
                processor.processException(e);
            }
        };

        try {
            ragClientApi.chatCompletions(request, chatResponseHandler);
        } catch (Exception e) {
            log.error("处理Chat时异常: {}", e.getMessage(), e);
            throw new RuntimeException("处理Chat时异常", e);
        }

        return processor.processCompletion(dataBuffer);
    }

    protected String extractChatFromJson(String json) {
        try {
            if (json == null || json.isEmpty())
                return "";
            JSONObject jsonObj = JSON.parseObject(json);
            if (jsonObj.containsKey("choices")) {
                JSONArray choices = jsonObj.getJSONArray("choices");
                if (choices != null && !choices.isEmpty()) {
                    JSONObject delta = choices.getJSONObject(0).getJSONObject("delta");
                    if (delta != null && delta.containsKey("content")) {
                        return delta.getString("content");
                    }
                }
            }
            return "";
        } catch (Exception e) {
            log.error("[extractChatFromJson]:解析JSON({})错误: {}", json, e.getMessage());
            return "";
        }
    }


    public void removeDb(Long dataSourceId) {
        UserContext userContext = ContextUtils.getUserContext();
        // 查找已存在的 dbInfo
        IqsDbInfo dbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, dataSourceId)
//                .eq(IqsDbInfo::getUserId, userContext.getId())
        );
        // 删除数据库信息
        iqsDbInfoMapper.delete(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, dataSourceId)
//                .eq(IqsDbInfo::getUserId, userContext.getId())
        );

        // 删除相关表信息
        List<IqsDbTableInfo> tables = iqsDbTableInfoMapper.selectList(new LambdaQueryWrapper<IqsDbTableInfo>().eq(IqsDbTableInfo::getDbId, dbInfo.getId()));
        for (IqsDbTableInfo table : tables) {
            iqsDbColumnInfoMapper.delete(new LambdaQueryWrapper<IqsDbColumnInfo>().eq(IqsDbColumnInfo::getTableId, table.getId()));
            iqsDbForeignKeyInfoMapper.delete(new LambdaQueryWrapper<IqsDbForeignKeyInfo>().eq(IqsDbForeignKeyInfo::getTableId, table.getId()));
            iqsDbTableInfoMapper.deleteById(table.getId());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public List<IqsDbForeignKeyInfo> updateForeignKeyInfo(List<ForeignKeyInfo> fkList, IqsDbTableInfo tableInfo,
                                                          List<IqsDbTableInfo> tableInfos, int fkSourceType, List<IqsDbForeignKeyInfo> dbForeignKeys) {
        ///**
        //     * 主键ID
        //     */
        //    private Long id;
        //
        //    /**
        //     * 外键约束名称
        //     */
        //    private String constraintName;
        //
        //    /**
        //     * 当前表ID
        //     */
        //    private Long tableId;
        //
        //    /**
        //     * 当前表名称
        //     */
        //    private String tableName;
        //
        //    /**
        //     * 当前表的外键字段名
        //     */
        //    private String columnName;
        //
        //    /**
        //     * 引用表所在的数据库/Schema
        //     */
        //    private String refSchemaName;
        //
        //    /**
        //     * 引用的表ID
        //     */
        //    private Long refTableId;
        //
        //    /**
        //     * 引用的表名
        //     */
        //    private String refTableName;
        //
        //    /**
        //     * 引用表的字段名
        //     */
        //    private String refColumnName;
        //
        //    /**
        //     * 外键说明（可选）
        //     */
        //    private String description;
        //
        //    /**
        //     * 前端描述（供前端编辑或展示）
        //     */
        //    private String frontendDesc;
        //
        //    /**
        //     * 连线样式：solid=实线，dashed=虚线（前端用）
        //     */
        //    private String lineStyle;
        //
        //    /**
        //     * 外键来源类型：1=数据源原生schema 2=用户编辑添加 3=llm推理外键
        //     */
        //    private Integer fkSourceType;
        List<IqsDbForeignKeyInfo> foreignKeyInfos = new ArrayList<>();
        for (ForeignKeyInfo field : fkList) {
            // 查找是否已存在相同的外键信息
            IqsDbForeignKeyInfo existingForeignKey = dbForeignKeys != null ? dbForeignKeys.stream()
                    .filter(fk ->
                            fk.getColumnName().equals(field.getColumnName())
                                    && fk.getTableId().equals(tableInfo.getId())
                                    && fk.getRefTableName().equals(field.getRefTableName())
                                    && fk.getRefColumnName().equals(field.getRefColumnName())
                    )
                    .findFirst()
                    .orElse(new IqsDbForeignKeyInfo()) : new IqsDbForeignKeyInfo();

            IqsDbForeignKeyInfo foreignKey = new IqsDbForeignKeyInfo();
            foreignKey.setTableId(tableInfo.getId());
            foreignKey.setTableName(tableInfo.getName());
            foreignKey.setConstraintName(field.getConstraintName());
            foreignKey.setColumnName(field.getColumnName());
            foreignKey.setRefSchemaName(field.getRefTableSchema());

            // 查找引用表的ID
            tableInfos.stream()
                    .filter(t -> t.getName().equals(field.getRefTableName()))
                    .findFirst().ifPresent(refTable -> foreignKey.setRefTableId(refTable.getId()));
            foreignKey.setRefTableName(field.getRefTableName());
            foreignKey.setRefColumnName(field.getRefColumnName());
            // 数据源原生与用户编辑的为实线，LLM推理的为虚线
            foreignKey.setLineStyle(fkSourceType == 3 ? "dashed" : "solid");
            foreignKey.setDescription(null);
            foreignKey.setFrontendDesc(existingForeignKey.getFrontendDesc());
            foreignKey.setFkSourceType(fkSourceType); // 设置外键来源类型
            iqsDbForeignKeyInfoMapper.insert(foreignKey);
            foreignKeyInfos.add(foreignKey);
        }

        return foreignKeyInfos;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<IqsDbColumnInfo> updateColumnInfo(List<ColumnInfo> fields, IqsDbTableInfo tableInfo, List<IqsDbColumnInfo> dbFields, List<TableDescResult.FieldDesc> llmFieldDescList) {
        ///**
        //     * 主键ID
        //     */
        //    private Long id;
        //
        //    /**
        //     * 所属表ID
        //     */
        //    private Long tableId;
        //
        //    /**
        //     * 所属表名称
        //     */
        //    private String tableName;
        //
        //    /**
        //     * 字段名称
        //     */
        //    private String name;
        //
        //    /**
        //     * 字段类型（如 VARCHAR、INT 等）
        //     */
        //    private String dataType;
        //
        //    /**
        //     * 字段长度
        //     */
        //    private Long length;
        //
        //    /**
        //     * 字段精度（仅数值类型有效）
        //     */
        //    private Integer numericPrecision;
        //
        //    /**
        //     * 字段顺序
        //     */
        //    private Integer idx;
        //
        //    /**
        //     * 主键标记：0=否，1=是
        //     */
        //    private Integer primaryKeyFlag;
        //
        //    /**
        //     * 字段描述
        //     */
        //    private String description;
        //
        //    /**
        //     * 字段前端描述（供前端编辑或展示）
        //     */
        //    private String frontendDesc;
        //
        //    /**
        //     * 大模型推理描述
        //     */
        //    private String llmDesc;
        List<IqsDbColumnInfo> columnInfos = new ArrayList<>();
        for (ColumnInfo field : fields) {
            IqsDbColumnInfo existingColumn = new IqsDbColumnInfo();
            if (dbFields != null) {
                existingColumn = dbFields.stream()
                        .filter(c -> c.getName().equals(field.getName()))
                        .findFirst()
                        .orElse(new IqsDbColumnInfo());
            }
            TableDescResult.FieldDesc llmColumnInfo = new TableDescResult.FieldDesc();
            if (llmFieldDescList != null) {
                llmColumnInfo = llmFieldDescList.stream()
                        .filter(f -> f.getName().equals(field.getName()))
                        .findFirst()
                        .orElse(new TableDescResult.FieldDesc());
            }
            IqsDbColumnInfo column = new IqsDbColumnInfo();
            column.setTableId(tableInfo.getId());
            column.setTableName(tableInfo.getName());
            column.setName(field.getName());
            column.setDataType(field.getDataType());
            column.setLength(field.getLength());
            column.setNumericPrecision(field.getPrecision());
            column.setIdx(field.getIdx());
            column.setPrimaryKeyFlag(field.isPrimaryKey() ? 1 : 0);
            column.setDescription(field.getDescription());
            column.setFrontendDesc(existingColumn.getFrontendDesc());
            column.setLlmDesc(llmColumnInfo.getInferredDescription());
            iqsDbColumnInfoMapper.insert(column);
            columnInfos.add(column);
        }
        return columnInfos;
    }

    @Transactional(rollbackFor = Exception.class)
    public IqsDbTableInfo updateTableInfo(TableInfo tableInfo, Long dbId, String frontDesc,Integer inGraphState, String llmDesc) {
        ///**
        //     * 主键ID
        //     */
        //    private Long id;
        //
        //    /**
        //     * 所属数据库ID
        //     */
        //    private Long dbId;
        //
        //    /**
        //     * 表名
        //     */
        //    private String name;
        //
        //    /**
        //     * 表描述
        //     */
        //    private String description;
        //
        //    /**
        //     * 前端描述（供前端编辑或展示）
        //     */
        //    private String frontendDesc;
        //
        //    /**
        //     * 大模型推理描述
        //     */
        //    private String llmDesc;
        //
        //    /**
        //     * 表别名（用于前端展示）
        //     */
        //    private String alias;
        //
        //    /**
        //     * 前端图信息
        //     */
        //    private String graphInfo;
        //
        //    /**
        //     * 拓展字段
        //     */
        //    private String extInfo;
        //
        //    /**
        //     * 缓存数据信息
        //     */
        //    private String recordInfo;
        IqsDbTableInfo table = new IqsDbTableInfo();
        table.setDbId(dbId);
        table.setName(tableInfo.getName());
        table.setDescription(tableInfo.getDescription());
        table.setFrontendDesc(frontDesc);
        table.setLlmDesc(llmDesc);
        table.setAlias(tableInfo.getAlias());
        table.setRecordInfo(JSON.toJSONString(tableInfo.getData(), SerializerFeature.DisableCircularReferenceDetect));
        tableInfo.setData(null); // 清除data字段，避免存储不必要的数据
        table.setExtInfo(JSON.toJSONString(tableInfo, SerializerFeature.DisableCircularReferenceDetect));
        iqsDbTableInfoMapper.insert(table);
        return table;
    }

    @Transactional(rollbackFor = Exception.class)
    public IqsDbInfo updateDbInfo(IqsDbInfo req, int buildStatus, String promptDesc) {
        req.setBuildStatus(buildStatus);
        req.setPromptDesc(promptDesc);
        iqsDbInfoMapper.updateById(req);
        return req;
    }

    public void sendAndLog(SseEmitter emitter, String content, Long dbId, int stage) {
        if (emitter != null) {
            try {
                emitter.send(SseEmitter.event().data(content).id(UUID.randomUUID().toString()));
            } catch (Exception e) {
                log.error("发送SSE事件失败: {}", content, e);
            }
        }

        log.info("===>: {}", content);
        self().logSimple(content, dbId, stage);
    }

    public List<SimpleIqsDbInfoVO> allDataSource(AllDataSourceFilterDto dto) {
        try {
            //获取用户下所有数据源信息
            UserContext user = ContextUtils.getUserContext();
            LambdaQueryWrapper<IqsDbInfo> wrapper = buildAllDataSourceWrapper(dto, user);

            List<IqsDbInfo> dbInfos = iqsDbInfoMapper.selectList(wrapper);
            String token = ContextUtils.getContext().getRequest().getCredential().getUserToken().getToken();
            Map<String, DS> stringDSMap = datasourceFetcher.fetchMap(token);
            log.info("获取到数据源信息: {}", JSON.toJSONString(stringDSMap, SerializerFeature.DisableCircularReferenceDetect));
            stringDSMap.forEach((k, v) -> {
                DS ds = stringDSMap.get(k);
                IqsDbInfo existDbInfo = dbInfos.stream().filter(db -> db.getDataSourceId().equals(k)).findFirst().orElse(null);
                if (existDbInfo != null) {
                    // 如果数据源已存在，则更新信息
                    existDbInfo.setDsName(ds.getName());
                    existDbInfo.setDescription(ds.getDesc());
                    iqsDbInfoMapper.updateById(existDbInfo);
                } else {
                    // 如果数据源不存在，则创建新的数据源信息
                    IqsDbInfo iqsDbInfo = new IqsDbInfo();
                    iqsDbInfo.setDataSourceId(ds.getId());
                    iqsDbInfo.setUsername(ds.getUser());
                    iqsDbInfo.setPassword(ds.getPwd());
                    iqsDbInfo.setUrl(ds.getUrl());
                    iqsDbInfo.setName(ds.getDbName());
                    iqsDbInfo.setDsName(ds.getName());
                    iqsDbInfo.setDescription(ds.getDesc());
                    iqsDbInfo.setBussType(ds.getType().name());
                    iqsDbInfo.setDbType(ds.getDbType());
                    iqsDbInfo.setBuildStatus(0); // 默认构建状态为0
//                    iqsDbInfo.setUserId(user.getId());
                    iqsDbInfoMapper.insert(iqsDbInfo);
                }
            });
            //再次查询所有数据源信息
            List<IqsDbInfo> updatedDbInfos = iqsDbInfoMapper.selectList(
                    new LambdaQueryWrapper<IqsDbInfo>()
                            .in(IqsDbInfo::getDataSourceId, stringDSMap.keySet())
            );
            return updatedDbInfos.stream()
                    .map(db -> {
                        SimpleIqsDbInfoVO vo = JSON.parseObject(JSON.toJSONString(db, SerializerFeature.DisableCircularReferenceDetect), SimpleIqsDbInfoVO.class);
                        vo.setDataSourceName(db.getDsName());
                        vo.setDescription(StringUtils.isBlank(db.getPromptDesc()) ? db.getDescription() : db.getPromptDesc());
                        vo.setHostUrl(extractHostPort(db.getUrl()));
                        return vo;
                    })
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("获取所有数据源信息失败", e);
            return Collections.emptyList();
        }
    }

    public static String extractHostPort(String jdbcUrl) {
        // 支持MySQL、Kingbase、达梦等常见JDBC格式
        String regex = "jdbc:(mysql|kingbase8|dm)://([^/?]+)";
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(regex);
        java.util.regex.Matcher matcher = pattern.matcher(jdbcUrl);
        if (matcher.find()) {
            return matcher.group(2); // 第二组是host:port
        }
        return null; // 匹配不到时返回null
    }


    public LambdaQueryWrapper<IqsDbInfo> buildAllDataSourceWrapper(AllDataSourceFilterDto dto, UserContext user) {
        LambdaQueryWrapper<IqsDbInfo> wrapper = new LambdaQueryWrapper<IqsDbInfo>();

        if (StringUtils.isNotBlank(dto.getKeyword())) {
            //第一个检索支持 连接名称、连接描述、连接地址、连接库名进行检索
            wrapper.and(w -> w
                    .like(IqsDbInfo::getDsName, dto.getKeyword())
                    .or()
                    .like(IqsDbInfo::getDescription, dto.getKeyword())
                    .or()
                    .like(IqsDbInfo::getUrl, dto.getKeyword())
                    .or()
                    .like(IqsDbInfo::getName, dto.getKeyword())
                    .or()
                    .like(IqsDbInfo::getPromptDesc, dto.getKeyword())
            );
        }

        if (Objects.nonNull(dto.getBuildStatus())) {
            wrapper.eq(IqsDbInfo::getBuildStatus, dto.getBuildStatus());
        }
        return wrapper;
    }


    /**
     * 存放sql信息
     */
    public Object doSync(Boolean all, Map<String, Map<String, TableInfo>> data) {
        if (!enableDoSync){
            log.info("测试环境不启用数据源同步功能, 返回空列表");
            return new ArrayList<>();
        }
        log.info("开始同步数据源信息: all={}, data={}, useHttp={}", all, JSON.toJSONString(data, SerializerFeature.DisableCircularReferenceDetect),useHttp);
        if (useHttp) {
            RestTemplate restTemplate = new RestTemplate();
            DataSourceParam param = new DataSourceParam();
            param.setAll(true);
            param.setTableInfoMap(data);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<DataSourceParam> requestEntity = new HttpEntity<>(param, headers);
            ResponseEntity<String> response = restTemplate.exchange(
                    mcpBaseUrl + "/sync/putTableInfoByDataSource",
                    HttpMethod.POST,
                    requestEntity,
                    String.class
            );
            log.info("同步数据源信息响应: code={}, body={}", response.getStatusCode(), response.getBody());
            JSONObject responseJson = JSON.parseObject(response.getBody());
            if (
                    response.getStatusCode() != HttpStatus.OK ||
                            responseJson == null ||
                            responseJson.get("code") == null ||
                            !Integer.valueOf(0).equals(responseJson.get("code"))
            ) {
                log.error("同步数据源信息失败: {}", response.getBody());
                throw new RuntimeException("同步数据源信息失败: " + response.getBody());
            }

            return response.getBody();
        }else {
            Object obj = new ArrayList<>();
            McpSchema.CallToolRequest request = new McpSchema.CallToolRequest(
                    "putTableInfoByDataSource",
                    Map.of("arg0", all, "arg1", data));
            //直接调用mcp服务
            McpSchema.CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
            if (!callToolResult.isError()) {
                obj = callToolResult.content().get(0);
                return obj;
            }
            return obj;
        }
    }


    public void doAsync(Boolean all, Map<String, Map<String, TableInfo>> data) {
        try {
            new Thread(() -> {
                log.info("开始异步同步数据源信息");
                doSync(all, data);
            }).start();
        }catch (Exception e){
            log.error("同步数据源信息失败: {}", e.getMessage(), e);
            throw new RuntimeException("同步数据源信息失败", e);
        }
    }

    @Setter
    @Getter
    static class DataSourceParam {
        private Boolean all;
        private Map<String, Map<String, TableInfo>> tableInfoMap;
    }

    @Transactional(propagation = REQUIRES_NEW)
    public void logSimple(String msg, Long dbId, int stage) {
        try {
            if (stage < 0) {
                log.info("阶段小于0,不进行记录: dbId={}, msg={}, stage={}", dbId, msg, stage);
                return;
            }
            IqsDbLogs logs = new IqsDbLogs();
            logs.setDbId(dbId);
            logs.setInfo(msg);
            logs.setCreateTime(LocalDateTime.now());
            logs.setStage(stage);
            logsMapper.insert(logs);
        } catch (Exception e) {
            log.error("记录日志失败: dbId={}, msg={}", dbId, msg, e);
        }
    }

    public TestConnectionVO testConnection(String dataSourceId) {
        try {
            IqsDbInfo iqsDbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                    .eq(IqsDbInfo::getDataSourceId, dataSourceId)
            );// 模拟用户ID，实际应用中应从上下文获取

            if (iqsDbInfo == null) {
                log.error("测试数据库连接失败: 数据源不存在或未授权: dataSourceId={}", dataSourceId);
                return new TestConnectionVO(0);
            }

            DbInitHandler dbInitHandler = new DbInitHandler(iqsDbInfoToDbInfo(iqsDbInfo), null);
            return new TestConnectionVO(dbInitHandler.testConnect() ? 1 : 0);
        } catch (Exception e) {
            log.error("测试数据库连接失败: {}", e.getMessage(), e);
            return new TestConnectionVO(0);
        }
    }

    public void syncConnection(String syncDataSourceId) {
        String lockKey = getLockKey(syncDataSourceId);
        //单位s,配置2小时
        boolean tryLock = timeoutLockManager.tryLock(lockKey, 2 * 60 * 60);
        try {
            if (!tryLock) {
                log.warn("[syncConnection] 获取锁失败,数据源正在更新中: {}", lockKey);
                throw new RuntimeException("数据源正在更新中，请稍后再试");
            }else {
                log.info("[syncConnection] 获取锁成功: {}", lockKey);
            }
            log.info("开始同步数据源: {}", syncDataSourceId);
            Context context = ContextUtils.getContext();
            UserContext user = ContextUtils.getUserContext();
            IqsDbInfo localDbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                            .eq(IqsDbInfo::getDataSourceId, syncDataSourceId)
//                    .eq(IqsDbInfo::getUserId, user.getId())
            );
            if (localDbInfo == null) {
                log.warn("本地未找到数据源: {}", syncDataSourceId);
                return;
            }
            if (localDbInfo.getBuildStatus() == 1) {
                log.warn("数据源正在构建中: {}", syncDataSourceId);
                return; // 如果正在构建中，则不进行同步
            }

            //获取数据源状态,进行相应的处理
            int buildStatus = localDbInfo.getBuildStatus();

            // 设置为构建中状态
            localDbInfo.setBuildStatus(1);
            iqsDbInfoMapper.updateById(localDbInfo);

            log.info("开始初始化数据源: {}", syncDataSourceId);
            new Thread(() -> {
                try {
                    if (buildStatus == 0) {
                        //开始构建
                        initDb(iqsDbInfoToDbInfo(localDbInfo), user, null,context);
                    } else if (buildStatus == 2) {
                        updateDb(iqsDbInfoToDbInfo(localDbInfo), user, null,context);
                    } else {
                        log.warn("数据源状态异常: {}", syncDataSourceId);
                    }
                } catch (Exception e) {
                    log.error("同步数据源失败: {}", syncDataSourceId, e);
                    if (buildStatus == 0) {
                        // 同步完成后将状态设置为未构建
                        localDbInfo.setBuildStatus(0);
                        iqsDbInfoMapper.updateById(localDbInfo);
                        sendAndLog(null, "数据源同步出错，已重置状态为未构建: " + syncDataSourceId, localDbInfo.getId(), 100);
                        log.info("数据源同步出错，已重置状态为未构建: syncDataSourceId={}", syncDataSourceId);
                    } else if (buildStatus == 2) {
                        // 同步完成后将状态设置为构建完成
                        localDbInfo.setBuildStatus(2);
                        iqsDbInfoMapper.updateById(localDbInfo);
                        sendAndLog(null, "数据源同步出错，已重置状态为构建完成: " + syncDataSourceId, localDbInfo.getId(), 100);
                        log.info("数据源同步出错，已重置状态为构建完成: syncDataSourceId={}", syncDataSourceId);
                    }

                }
            }).start();
        } catch (Exception e) {
            log.error("同步数据源失败: {}", syncDataSourceId, e);
            throw new RuntimeException("同步数据源失败" + e.getMessage(), e);
        }finally {
            if (tryLock) {
                log.info("[syncConnection] 释放锁: {}", lockKey);
                timeoutLockManager.unlock(lockKey);
            }
        }
    }

    @Transactional
    public void updateDb(DbInfo req, UserContext user, SseEmitter emitter,Context context) {
        int stageNum = 0;
        log.info("开始更新数据库信息: req={}, user={}", JSON.toJSONString(req), JSON.toJSONString(user));
        //根据用户id与数据源id查询是否存在数据库信息
        IqsDbInfo existingDbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, req.getId())
//                .eq(IqsDbInfo::getUserId, user.getId())
        );

        if (existingDbInfo == null) {
            //如果不存在，则报错
            log.error("初始化数据库失败: 数据源不存在或未授权: dbinfo={}", JSON.toJSONString(req));
            return;
        }

        //获取当前时刻的全量图信息
        DbHistoryFullGraphPo oldGraphPo = getLatestFullGraph(existingDbInfo.getId());

        //获取表,字段,外键信息
        List<IqsDbTableInfo> allTables = iqsDbTableInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbTableInfo>().eq(IqsDbTableInfo::getDbId, existingDbInfo.getId()));
        List<IqsDbColumnInfo> allColumns = iqsDbColumnInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbColumnInfo>().in(!allTables.isEmpty(), IqsDbColumnInfo::getTableId,
                        allTables.stream().map(IqsDbTableInfo::getId).collect(Collectors.toSet())));

        List<IqsDbForeignKeyInfo> allFks = iqsDbForeignKeyInfoMapper.selectList(new LambdaQueryWrapper<IqsDbForeignKeyInfo>()
                .in(!allTables.isEmpty(), IqsDbForeignKeyInfo::getTableId,
                        allTables.stream().map(IqsDbTableInfo::getId).collect(Collectors.toSet())));

        //删除日志,不回滚
        removeLogs(existingDbInfo.getId());

        //清理表,字段,外键信息
        iqsDbForeignKeyInfoMapper.delete(new LambdaQueryWrapper<IqsDbForeignKeyInfo>().in(!allTables.isEmpty(), IqsDbForeignKeyInfo::getTableId,
                allTables.stream().map(IqsDbTableInfo::getId).collect(Collectors.toSet())));
        iqsDbColumnInfoMapper.delete(new LambdaQueryWrapper<IqsDbColumnInfo>().in(!allTables.isEmpty(), IqsDbColumnInfo::getTableId,
                allTables.stream().map(IqsDbTableInfo::getId).collect(Collectors.toSet())));
        iqsDbTableInfoMapper.delete(new LambdaQueryWrapper<IqsDbTableInfo>().eq(IqsDbTableInfo::getDbId, existingDbInfo.getId()));

        //第一步:获取schema信息,占总进度20
        List<TableInfo> tableInfoList = initTableInfos(req, emitter, existingDbInfo, stageNum, stageNum + 20);
        stageNum += 20;
        log.info("查询到的表信息:dbInfo={}, tableInfoList={}", JSON.toJSONString(existingDbInfo), JSON.toJSONString(tableInfoList));

        //第二步:推理数据库描述,占总进度10
        String promptDesc = queryLLmDbDesc(existingDbInfo, tableInfoList, stageNum, stageNum + 10);
        stageNum += 10;
        log.info("推理数据库描述结果: dbInfo={}, llmDbDesc={}", JSON.toJSONString(existingDbInfo), promptDesc);

        //第二步:推理表描述,占总进度30
        Map<String, TableDescResult> llmDescList = queryMdDescList(emitter, existingDbInfo, tableInfoList, stageNum, stageNum + 30,
                context.getRequest().getCredential().getUserToken().getToken());
        stageNum += 30;
        log.info("推理表描述结果: dbInfo={}, llmDescList={}", JSON.toJSONString(existingDbInfo), JSON.toJSONString(llmDescList));

        List<TableInfo> copyTableInfoList = JSON.parseArray(JSON.toJSONString(tableInfoList), TableInfo.class);
        List<TableInfo> useFkTableInfos = buildUpdateTableInfoList(copyTableInfoList, allTables, allColumns, allFks);

        //第二步:推理外键关系,占总进度30
        String llmChatCore = queryAgentFkList(emitter, existingDbInfo, useFkTableInfos, stageNum, stageNum + 30);
        stageNum += 30;
        log.info("推理外键关系结果: dbInfo={}, llmChatCore={}", JSON.toJSONString(existingDbInfo), llmChatCore);
        Map<String, List<ForeignKeyInfo>> foreignKeyMap = buildForeignKeyMap(emitter, existingDbInfo, llmChatCore);

        //第三步:更新数据库与外键信息,占总进度20
        List<IqsDbTableInfo> tableInfos = new ArrayList<>();
        for (TableInfo tableInfo : tableInfoList) {
            //可能前端有更新
            IqsDbTableInfo iqsDbTableInfo = allTables.stream().filter(t -> t.getName().equals(tableInfo.getName())).findFirst().orElse(new IqsDbTableInfo());

            // 更新表信息
            IqsDbTableInfo dbTableInfo = self().updateTableInfo(
                    tableInfo, existingDbInfo.getId(),
                    iqsDbTableInfo.getFrontendDesc(),
                    iqsDbTableInfo.getInGraphState(),
                    getLlmTableDesc(llmDescList, tableInfo.getName())
            );
            tableInfos.add(dbTableInfo);

            //可能前端字段有更新
            Map<String, List<IqsDbColumnInfo>> tableName2Columns = allColumns.stream()
                    .collect(Collectors.groupingBy(col -> {
                        String tableName = allTables.stream().filter(t -> t.getId().equals(col.getTableId()))
                                .findFirst().map(IqsDbTableInfo::getName).orElse("");
                        return tableName;
                    }));

            List<IqsDbColumnInfo> iqsDbColumnInfoList = tableName2Columns.getOrDefault(tableInfo.getName(), Collections.emptyList());

            // 更新列信息
            List<IqsDbColumnInfo> columnInfos = self().updateColumnInfo(tableInfo.getFields(), dbTableInfo, iqsDbColumnInfoList,
                    getLlmFieldDescList(llmDescList, tableInfo.getName()));
            if (columnInfos.isEmpty()) {
                log.error("更新列信息失败,列信息为空: dbTableInfo={}, tableInfo={}", JSON.toJSONString(dbTableInfo), JSON.toJSONString(tableInfo));
                sendAndLog(emitter, "更新列信息失败,列信息为空: " + tableInfo.getName(), existingDbInfo.getId(), 80);
                throw new RuntimeException("更新列信息失败: " + tableInfo.getName());
            }
        }

        // 更新外键信息
        for (int i = 0; i < tableInfos.size(); i++) {
            IqsDbTableInfo iqsDbTableInfo = tableInfos.get(i);

            TableInfo tableInfo = tableInfoList.stream().filter(t -> t.getName().equals(iqsDbTableInfo.getName())).findFirst().orElse(null);
            if (tableInfo == null) {
                log.warn("未找到表的信息，无法更新外键信息: dbTableInfo={}, iqsDbTableInfo={}", JSON.toJSONString(iqsDbTableInfo), JSON.toJSONString(iqsDbTableInfo));
                continue;
            }
            List<ForeignKeyInfo> relations = tableInfo.getRelations();
            //处理数据库原生的外键信息
            self().updateForeignKeyInfo(relations, iqsDbTableInfo, tableInfos, 1, allFks.stream().filter(fk -> fk.getTableId().equals(iqsDbTableInfo.getId())).toList());

            //处理用户新增,且源表与目的表的字段都存在,且在数据库原生中没有的外键
            //保留剩下的
            List<IqsDbForeignKeyInfo> userIqsFkList = getIqsDbForeignKeyInfos(allFks, tableInfoList, iqsDbTableInfo, tableInfo, relations);
            List<ForeignKeyInfo> userFkList = getForeignKeyInfos(userIqsFkList);

            if (!userFkList.isEmpty()) {
                // 更新用户新增的外键信息
                self().updateForeignKeyInfo(userFkList, iqsDbTableInfo, tableInfos, 2, userIqsFkList);
            }

            //处理LLM推理的外键信息
            if (CollectionUtils.isNotEmpty(foreignKeyMap.keySet())) {
                //过滤出属于当前表且原生外键中不存在的LLM推理外键
                List<ForeignKeyInfo> llmFkFiltered = foreignKeyMap.getOrDefault(iqsDbTableInfo.getName(), new ArrayList<>()).stream().filter(fk -> relations.stream().noneMatch(r ->
                        r.getColumnName().equals(fk.getColumnName()) &&
                                r.getRefTableName().equals(fk.getRefTableName()) &&
                                r.getRefColumnName().equals(fk.getRefColumnName())
                )).toList();

                log.info("处理LLM推理的外键信息: dbTableInfo={}, tableInfo={}, llmFkFiltered={}",
                        JSON.toJSONString(iqsDbTableInfo), JSON.toJSONString(tableInfo), JSON.toJSONString(llmFkFiltered));

                if (CollectionUtils.isNotEmpty(llmFkFiltered)) {
                    self().updateForeignKeyInfo(llmFkFiltered, iqsDbTableInfo, tableInfos, 3, null);
                }
                //百分比
                int currentStage = stageNum + (i + 1) * (99 - stageNum) / tableInfos.size();
                sendAndLog(emitter, "更新外键信息完成: " + iqsDbTableInfo.getName(), existingDbInfo.getId(), currentStage);

            }
        }

        //第四步:更新数据库信息
        self().updateDbInfo(existingDbInfo, 2, promptDesc);
        sendAndLog(emitter, "更新数据库信息完成,开始同步数据...", existingDbInfo.getId(), 99);

        //生成图谱版本记录
        self().genHistoryVersion(user, existingDbInfo.getId(),oldGraphPo,1);

        doSync(existingDbInfo, true, null,false);
        sendAndLog(emitter, "数据同步完成", existingDbInfo.getId(), 100);

        sendAndLog(emitter, "数据库信息更新完成", existingDbInfo.getId(), 100);
    }

    public List<ForeignKeyInfo> getForeignKeyInfos(List<IqsDbForeignKeyInfo> userIqsFkList) {
        List<ForeignKeyInfo> userFkList = userIqsFkList.stream().map(fk -> {
            ForeignKeyInfo foreignKeyInfo = new ForeignKeyInfo();
            foreignKeyInfo.setConstraintName(fk.getConstraintName());
            foreignKeyInfo.setColumnName(fk.getColumnName());
            foreignKeyInfo.setRefTableSchema(fk.getRefSchemaName());
            foreignKeyInfo.setRefTableName(fk.getRefTableName());
            foreignKeyInfo.setRefColumnName(fk.getRefColumnName());
            return foreignKeyInfo;
        }).toList();
        return userFkList;
    }

    @NotNull
    public List<IqsDbForeignKeyInfo> getIqsDbForeignKeyInfos(List<IqsDbForeignKeyInfo> allFks, List<TableInfo> tableInfoList, IqsDbTableInfo iqsDbTableInfo, TableInfo tableInfo, List<ForeignKeyInfo> relations) {
        List<IqsDbForeignKeyInfo> userIqsFkList = allFks.stream()
                //保留用户新增的外键
                .filter(fk -> fk.getTableName().equals(iqsDbTableInfo.getName()) && fk.getFkSourceType() == 2)
                //保留且源表与目的表的字段都存在的外键
                .filter(fk -> tableInfo.getFields().stream().anyMatch(f -> f.getName().equals(fk.getColumnName())) &&
                        tableInfoList.stream()
                                .anyMatch(t -> t.getName().equals(fk.getRefTableName()) && t.getFields().stream().anyMatch(f -> f.getName().equals(fk.getRefColumnName()))))
                //保留在数据库原生中没有的外键
                .filter(fk -> relations.stream().noneMatch(r -> r.getColumnName().equals(fk.getColumnName()) &&
                        r.getRefTableName().equals(fk.getRefTableName()) &&
                        r.getRefColumnName().equals(fk.getRefColumnName())))
                .toList();
        return userIqsFkList;
    }

    public List<TableInfo> buildUpdateTableInfoList(
            List<TableInfo> tableInfoList,            // 新抓取到的schema信息
            List<IqsDbTableInfo> allTables,           // 历史所有表
            List<IqsDbColumnInfo> allColumns,         // 历史所有字段
            List<IqsDbForeignKeyInfo> allFks          // 历史所有外键
    ) {
        // 1. 新schema表名集合
        Set<String> freshTableNames = tableInfoList.stream()
                .map(TableInfo::getName)
                .collect(Collectors.toSet());

        // 2. 新schema字段集合（表名:字段名）
        Set<String> freshTableColumnPairs = tableInfoList.stream()
                .flatMap(t -> t.getFields().stream().map(f -> t.getName() + ":" + f.getName()))
                .collect(Collectors.toSet());

        // 3. 历史表id->表名，表名->表对象
        Map<Long, String> tableId2Name = allTables.stream()
                .collect(Collectors.toMap(IqsDbTableInfo::getId, IqsDbTableInfo::getName));
        Map<String, IqsDbTableInfo> name2OldTable = allTables.stream()
                .collect(Collectors.toMap(IqsDbTableInfo::getName, t -> t));

        // 4. 历史字段分组
        Map<Long, List<IqsDbColumnInfo>> tableId2Columns = allColumns.stream()
                .collect(Collectors.groupingBy(IqsDbColumnInfo::getTableId));

        List<TableInfo> result = new ArrayList<>();

        for (TableInfo freshTable : tableInfoList) {
            // 合并表级前端属性
            IqsDbTableInfo oldTable = name2OldTable.get(freshTable.getName());
            if (oldTable != null) {
                // 可按需合并的属性
                freshTable.setAlias(oldTable.getAlias());
                // description 和 frontendDesc 合并逻辑：优先description
                if (oldTable.getDescription() != null && !oldTable.getDescription().isEmpty()) {
                    freshTable.setDescription(oldTable.getDescription());
                } else if (oldTable.getFrontendDesc() != null && !oldTable.getFrontendDesc().isEmpty()) {
                    freshTable.setDescription(oldTable.getFrontendDesc());
                }
                // freshTable.setGraphInfo(oldTable.getGraphInfo()); //如需要可加
            }

            // 合并字段级前端属性
            // 1. 建立“表名->老字段List”映射
            Map<String, List<IqsDbColumnInfo>> tableName2OldColumns = new HashMap<>();
            for (IqsDbTableInfo oldTable1 : allTables) {
                String tableName = oldTable1.getName();
                List<IqsDbColumnInfo> cols = allColumns.stream()
                        .filter(c -> c.getTableId().equals(oldTable1.getId()))
                        .collect(Collectors.toList());
                tableName2OldColumns.put(tableName, cols);
            }

            // 2. 在插入新字段时做前端属性合并
            for (ColumnInfo newField : freshTable.getFields()) {
                List<IqsDbColumnInfo> oldCols = tableName2OldColumns.getOrDefault(freshTable.getName(), Collections.emptyList());
                IqsDbColumnInfo matched = oldCols.stream().filter(c -> c.getName().equals(newField.getName())).findFirst().orElse(null);
                if (matched != null) {
                    newField.setDescription(matched.getFrontendDesc());
                }
            }


            // 合并外键：新schema原生外键 + 保留用户自定义（源表/目标表/字段都存在新schema）
            List<ForeignKeyInfo> mergedRelations = new ArrayList<>();
            if (freshTable.getRelations() != null) {
                mergedRelations.addAll(freshTable.getRelations());
            }
            // 用户自定义外键
            List<ForeignKeyInfo> userFkList = allFks.stream()
                    .filter(fk -> fk.getFkSourceType() == 2) // 用户自定义
                    .filter(fk -> {
                        // 源表必须是当前表
                        String srcTableName = tableId2Name.get(fk.getTableId());
                        if (!freshTable.getName().equals(srcTableName)) return false;
                        // 源字段在当前表
                        boolean srcColExists = freshTable.getFields().stream()
                                .anyMatch(f -> f.getName().equals(fk.getColumnName()));
                        // 目标表及目标字段在新schema
                        boolean refTableExists = freshTableNames.contains(fk.getRefTableName());
                        boolean refColExists = tableInfoList.stream()
                                .filter(t -> t.getName().equals(fk.getRefTableName()))
                                .flatMap(t -> t.getFields().stream())
                                .anyMatch(f -> f.getName().equals(fk.getRefColumnName()));
                        return srcColExists && refTableExists && refColExists;
                    })
                    .map(fk -> {
                        ForeignKeyInfo info = new ForeignKeyInfo();
                        info.setConstraintName(fk.getConstraintName());
                        info.setColumnName(fk.getColumnName());
                        info.setRefTableSchema(fk.getRefSchemaName());
                        info.setRefTableName(fk.getRefTableName());
                        info.setRefColumnName(fk.getRefColumnName());
                        // 可选带前端属性
                        // info.setFrontendDesc(fk.getFrontendDesc());
                        return info;
                    })
                    .toList();

            // 合并并去重（以"column|refTable|refColumn"唯一）
            for (ForeignKeyInfo userFk : userFkList) {
                boolean exists = mergedRelations.stream()
                        .anyMatch(fk -> fk.getColumnName().equals(userFk.getColumnName())
                                && fk.getRefTableName().equals(userFk.getRefTableName())
                                && fk.getRefColumnName().equals(userFk.getRefColumnName()));
                if (!exists) mergedRelations.add(userFk);
            }
            freshTable.setRelations(mergedRelations);

            result.add(freshTable);
        }

        return result;
    }


    @Transactional(propagation = REQUIRES_NEW)
    public void removeLogs(Long dbInfoId) {
        // 删除日志信息
        logsMapper.delete(new LambdaQueryWrapper<IqsDbLogs>().eq(IqsDbLogs::getDbId, dbInfoId));
        log.info("删除数据库日志信息成功: dbInfoId={}", dbInfoId);
    }


    public DbInfo iqsDbInfoToDbInfo(IqsDbInfo iqs) {
        DbInfo dbInfo = new DbInfo();
        dbInfo.setId(iqs.getDataSourceId());
        dbInfo.setUrl(iqs.getUrl());
        dbInfo.setDbName(iqs.getName());
        dbInfo.setUsername(iqs.getUsername());
        dbInfo.setPassword(iqs.getPassword());
        dbInfo.setBussType(iqs.getBussType());
        dbInfo.setDescription(iqs.getDescription());
        dbInfo.setDbType(DatabaseType.valueOf(iqs.getDbType().toUpperCase()));
        return dbInfo;
    }

    public DbConn iqsDbInfoToDbConn(IqsDbInfo iqs) {
        //    private String id;
        //    private String type;
        //    private String url;
        //    private String dbName;
        //    private String user;
        //    private String pwd;
        //    private String desc;
        DbConn dbConn = new DbConn();
        dbConn.setId(iqs.getDataSourceId());
        dbConn.setType(iqs.getDbType());
        dbConn.setUrl(iqs.getUrl());
        dbConn.setDbName(iqs.getName());
        dbConn.setUser(iqs.getUsername());
        dbConn.setPwd(iqs.getPassword());
        dbConn.setDesc(iqs.getDescription());

        return dbConn;
    }

    @Transactional(rollbackFor = Exception.class)
    public IqsDbInfoVO graphById(String dataSourceId, Integer version) {
        long startTime = System.currentTimeMillis();
        String lockKey = getLockKey(dataSourceId);
        boolean tryLock = timeoutLockManager.tryLock(lockKey, 2 * 60 * 60);
        try {
            // 查询数据库信息
            IqsDbInfo dbInfo = iqsDbInfoMapper.selectOne(
                    new LambdaQueryWrapper<IqsDbInfo>()
                            .eq(IqsDbInfo::getDataSourceId, dataSourceId)
                    //.eq(IqsDbInfo::getUserId, user.getId())
            );
            if (dbInfo == null) {
                return null;
            }
            // 查询当前数据库下所有表
            List<IqsDbTableInfo> allTables = iqsDbTableInfoMapper.selectList(
                    new LambdaQueryWrapper<IqsDbTableInfo>().eq(IqsDbTableInfo::getDbId, dbInfo.getId()));
            if (CollectionUtils.isEmpty(allTables)) {
                log.warn("没有找到任何表信息: dataSourceId={}", dataSourceId);
                return null; // 如果没有表信息，直接返回null
            }

            UserContext user = ContextUtils.getUserContext();
            IqsDbGraphVersionHistory versionHistory ;

            //耗时1
            log.info("耗时1,time={}", System.currentTimeMillis() - startTime);
            startTime = System.currentTimeMillis();
            if (version == null) {
                IqsDbGraphVersionHistory latestVersion = getLatestVersion(dbInfo.getId());
                if (latestVersion == null) {
                    //判断版本表是否有记录,没有要先生成
                    //一般都会有,为了兼容老数据
                    self().genHistoryVersion(user,dbInfo.getId(),null,1);
                }
                //再次查询最新版本
                versionHistory = getLatestVersion(dbInfo.getId());
                version = versionHistory.getVersion();
            }else {
                //查询指定版本
                versionHistory = historyMapper.selectOne(new LambdaQueryWrapper<IqsDbGraphVersionHistory>()
                        .eq(IqsDbGraphVersionHistory::getDbId, dbInfo.getId())
                        .eq(IqsDbGraphVersionHistory::getVersion, version)
                );
            }

            //耗时2
            log.info("耗时2,time={}", System.currentTimeMillis() - startTime);
            startTime = System.currentTimeMillis();
            DbHistoryFullGraphPo fullGraphPo  = JSON.parseObject(versionHistory.getFullGraphJson(), DbHistoryFullGraphPo.class);
            allTables = fullGraphPo.getTableInfoList();
            List<IqsDbColumnInfo> columnInfoList = fullGraphPo.getColumnInfoList();
            List<IqsDbForeignKeyInfo> allFks = fullGraphPo.getForeignKeyInfoList();
            dbInfo = fullGraphPo.getDbInfo();

            Map<Long, List<IqsDbColumnInfoVO>> tableMap = new HashMap<>();
            for (IqsDbTableInfo tab : allTables) {
                // 查询表的字段信息
                List<IqsDbColumnInfo> columns = columnInfoList.stream()
                        .filter(col -> col.getTableId().equals(tab.getId())).toList();
                List<IqsDbColumnInfoVO> columnVOs = columns.stream().map(column -> {
                    IqsDbColumnInfoVO columnVO = new IqsDbColumnInfoVO();
                    columnVO.setId(column.getId());
                    columnVO.setTableId(column.getTableId());
                    columnVO.setTableName(column.getTableName());
                    columnVO.setName(column.getName());
                    columnVO.setDataType(column.getDataType());
                    columnVO.setLength(column.getLength());
                    columnVO.setNumericPrecision(column.getNumericPrecision());
                    columnVO.setIdx(column.getIdx());
                    columnVO.setPrimaryKeyFlag(column.getPrimaryKeyFlag());
                    columnVO.setDescription(column.getDescription());
                    columnVO.setFrontendDesc(column.getFrontendDesc());
                    columnVO.setLlmDesc(column.getLlmDesc());
                    return columnVO;
                }).toList();
                tableMap.put(tab.getId(), columnVOs);
            }

            //耗时3
            log.info("耗时3,time={}", System.currentTimeMillis() - startTime);
            startTime = System.currentTimeMillis();
            Set<Long> fkTableIds = allFks.stream().map(IqsDbForeignKeyInfo::getTableId).collect(Collectors.toSet());
            Set<Long> refTableIds = allFks.stream().map(IqsDbForeignKeyInfo::getRefTableId).collect(Collectors.toSet());

            Set<Long> useTableIdSet = new HashSet<>();
            useTableIdSet.addAll(fkTableIds);
            useTableIdSet.addAll(refTableIds);

            // 转换为VO
            List<IqsDbTableInfoVO> freeTableList = new ArrayList<>();
            List<IqsDbTableInfoVO> useTableList = new ArrayList<>();

            for (IqsDbTableInfo table : allTables) {
                IqsDbTableInfoVO vo = new IqsDbTableInfoVO();
                vo.setId(table.getId());
                vo.setDbId(table.getDbId());
                vo.setName(table.getName());
                vo.setDescription(table.getDescription());
                vo.setFrontendDesc(table.getFrontendDesc());
                vo.setLlmDesc(table.getLlmDesc());
                vo.setAlias(table.getAlias());
                vo.setGraphInfo(table.getGraphInfo());
                vo.setHeat(table.getHeat());
                vo.setFields(tableMap.getOrDefault(table.getId(), new ArrayList<>()));

                if (useTableIdSet.contains(table.getId()) || Integer.valueOf(1).equals(table.getInGraphState())) {
                    useTableList.add(vo);
                } else {
                    freeTableList.add(vo);
                }
            }

            //耗时4
            log.info("耗时4,time={}", System.currentTimeMillis() - startTime);
            startTime = System.currentTimeMillis();

            List<IqsDbForeignKeyInfoVO> relationList = allFks.stream().map(fk -> {
                IqsDbForeignKeyInfoVO vo = new IqsDbForeignKeyInfoVO();
                vo.setId(fk.getId());
                vo.setConstraintName(fk.getConstraintName());
                vo.setTableId(fk.getTableId());
                vo.setTableName(fk.getTableName());
                vo.setColumnName(fk.getColumnName());
                vo.setRefSchemaName(fk.getRefSchemaName());
                vo.setRefTableId(fk.getRefTableId());
                vo.setRefTableName(fk.getRefTableName());
                vo.setRefColumnName(fk.getRefColumnName());
                vo.setDescription(fk.getDescription());
                vo.setFrontendDesc(fk.getFrontendDesc());
                vo.setLlmDesc(fk.getLlmDesc());
                vo.setLineStyle(fk.getLineStyle());
                vo.setFkSourceType(fk.getFkSourceType());
                return vo;
            }).collect(Collectors.toList());

            //耗时5
            log.info("耗时5,time={}", System.currentTimeMillis() - startTime);
            startTime = System.currentTimeMillis();

            IqsDbInfoVO result = new IqsDbInfoVO();
            result.setDataSourceId(dbInfo.getDataSourceId());
            result.setName(dbInfo.getName());
            result.setFreeTableList(freeTableList);
            result.setUseTableList(useTableList);
            result.setRelationList(relationList);
            CalculateData(result,dbInfo);

            //查询最新版本记录
            result.setVersion(versionHistory.getVersion());
            result.setUserName(versionHistory.getUserName());
            result.setVersionCreateTime(DateTimeUtils.formatLocalDateTime(versionHistory.getCreateTime()));
            IqsDbGraphVersionHistory latestVersion = getLatestVersion(dbInfo.getId());
            result.setLatestVersion(versionHistory.getVersion().equals(latestVersion.getVersion()));

            //耗时6
            log.info("耗时6,time={}", System.currentTimeMillis() - startTime);

            return result;
        }catch (Exception e){
            log.error("获取图信息失败: dataSourceId={}, error={}", dataSourceId, e.getMessage(), e);
            throw new RuntimeException("获取图信息失败: " + e.getMessage(), e);
        }finally {
            if (tryLock) {
                timeoutLockManager.unlock(lockKey);
                log.info("[] 释放更新图信息锁: lockKey={}", lockKey);
            }
        }
    }

    public void CalculateData(IqsDbInfoVO result,IqsDbInfo dbInfo) {
        tableFetcherService.setDataSource(dbInfo);
        // 2. 更新 useTableList 中的 referenceCount
        List<IqsDbTableInfoVO> useTableList =result.getUseTableList();
        if(CollectionUtils.isNotEmpty(useTableList)){
            List<String> tableNameList = useTableList.stream().map(table -> table.getName()).collect(Collectors.toList());
            Map<String, Integer> tableCountMap = tableFetcherService.getTableCounts(null, tableNameList);
            for (IqsDbTableInfoVO table : useTableList) {
                String tableName = table.getName();
                if(tableCountMap != null && tableCountMap.containsKey(tableName)){
                    table.setVolume(tableCountMap.get(tableName));
                }
            }
        }
        // 3. 更新 freeTableList 中的 referenceCount
        List<IqsDbTableInfoVO> freeTableList =result.getFreeTableList();
        if(CollectionUtils.isNotEmpty(freeTableList)){
            List<String> tableNameList = freeTableList.stream().map(table -> table.getName()).collect(Collectors.toList());
            Map<String, Integer> tableCountMap = tableFetcherService.getTableCounts(null, tableNameList);
            for (IqsDbTableInfoVO table : freeTableList) {
                String tableName = table.getName();
                if(tableCountMap != null && tableCountMap.containsKey(tableName)){
                    table.setVolume(tableCountMap.get(tableName));
                }
            }
        }
    }

    public static String getLockKey(String dataSourceId) {
        return GRAPH_LOCK_UPDATE_KEY + ":" + dataSourceId;
    }


    @Transactional
    public void updateGraph(IqsDbInfoVO iqsDbInfoVO) {
        String lockKey = getLockKey(iqsDbInfoVO.getDataSourceId());
        boolean tryLock = timeoutLockManager.tryLock(lockKey, 2 * 60 * 60);
        try {
            if (!tryLock) {
                log.error("[updateGraph] 更新图信息失败: 数据源正在更新中，请稍后再试: lockKey={}", lockKey);
                throw new RuntimeException("数据源正在更新中，请稍后再试");
            }else {
                log.info("[updateGraph] 获取锁成功: {}", lockKey);
            }

            UserContext user = ContextUtils.getUserContext();
            IqsDbInfo iqsDbInfo = iqsDbInfoMapper.selectOne(
                    new LambdaQueryWrapper<IqsDbInfo>()
                            .eq(IqsDbInfo::getDataSourceId, iqsDbInfoVO.getDataSourceId())
                    // .eq(IqsDbInfo::getUserId, user.getId())
            );

            if (iqsDbInfo == null) {
                log.error("更新图信息失败: 数据源不存在或未授权: dataSourceId={}", iqsDbInfoVO.getDataSourceId());
                throw new IllegalArgumentException("数据源不存在或未授权");
            }

            //获取当前时刻的全量图信息
            DbHistoryFullGraphPo oldGraphPo = getLatestFullGraph(iqsDbInfo.getId());

            //有变动的表
            Set<IqsDbTableInfo> havaChangeTables = new HashSet<>();

            // 1. 更新表 frontendDesc
            List<IqsDbTableInfoVO> allTables = new ArrayList<>();
            allTables.addAll(iqsDbInfoVO.getFreeTableList());
            allTables.addAll(iqsDbInfoVO.getUseTableList());

            for (IqsDbTableInfoVO iqsDbTableInfoVO : iqsDbInfoVO.getUseTableList()) {
                //判断是否有一端连了外键
                boolean hasForeignKey = iqsDbInfoVO.getRelationList().stream()
                        .anyMatch(fk -> fk.getTableName().equals(iqsDbTableInfoVO.getName())
                                || fk.getRefTableName().equals(iqsDbTableInfoVO.getName()));
                if (!hasForeignKey){
                    //如果没有外键连接,则修改这个表的inGraphState
                    IqsDbTableInfo table = iqsDbTableInfoMapper.selectById(iqsDbTableInfoVO.getId());
                    table.setInGraphState(1);
                    iqsDbTableInfoMapper.updateById(table);
                }
            }

            //批量更新freeTableList的inGraphState为0
            List<Long> freeTableIds = iqsDbInfoVO.getFreeTableList().stream()
                    .map(IqsDbTableInfoVO::getId).toList();
            // 执行批量更新，将 in_graph_state 设置为 0
            if (!freeTableIds.isEmpty()) {
                iqsDbTableInfoMapper.update(
                        null,
                        new LambdaUpdateWrapper<IqsDbTableInfo>()
                                .in(IqsDbTableInfo::getId, freeTableIds)
                                .set(IqsDbTableInfo::getInGraphState, 0)
                );
            }

            for (IqsDbTableInfoVO tableVO : allTables) {
                IqsDbTableInfo table = iqsDbTableInfoMapper.selectById(tableVO.getId());

                //更新前端图信息
                if (table != null && !Objects.equals(table.getGraphInfo(), tableVO.getGraphInfo())) {
                    table.setGraphInfo(tableVO.getGraphInfo());
                    iqsDbTableInfoMapper.updateById(table);
                }

                // 更新表 frontendDesc
                if (table != null && !Objects.equals(table.getFrontendDesc(), tableVO.getFrontendDesc())) {
                    table.setFrontendDesc(tableVO.getFrontendDesc());
                    iqsDbTableInfoMapper.updateById(table);
                    log.info("[updateGraph] 更新表前端描述: tableId={}, frontendDesc={}", table.getId(), tableVO.getFrontendDesc());
                    havaChangeTables.add(table);
                }

                // 2. 更新字段 frontendDesc
                List<IqsDbColumnInfo> columns = iqsDbColumnInfoMapper.selectList(
                        new LambdaQueryWrapper<IqsDbColumnInfo>().eq(IqsDbColumnInfo::getTableId, tableVO.getId())
                );
                table.setColumns(columns);

                for (IqsDbColumnInfo column : columns) {
                    Optional<IqsDbColumnInfoVO> matched = tableVO.getFields().stream()
                            .filter(c -> c.getId().equals(column.getId()))
                            .findFirst();
                    if (matched.isPresent()) {
                        String newFrontendDesc = matched.get().getFrontendDesc();
                        if (!Objects.equals(column.getFrontendDesc(), newFrontendDesc)) {
                            column.setFrontendDesc(newFrontendDesc);
                            iqsDbColumnInfoMapper.updateById(column);
                            log.info("[updateGraph] 更新字段前端描述: columnId={}, frontendDesc={}", column.getId(), newFrontendDesc);
                            havaChangeTables.add(table);
                        }
                    }
                }
            }

            // 3. 处理外键：更新 + 删除 + 新增
            List<IqsDbForeignKeyInfo> dbFks = iqsDbForeignKeyInfoMapper.selectList(
                    new LambdaQueryWrapper<IqsDbForeignKeyInfo>()
                            .in(IqsDbForeignKeyInfo::getTableId, allTables.stream().map(IqsDbTableInfoVO::getId).collect(Collectors.toSet()))
            );
            Map<Long, IqsDbForeignKeyInfo> dbFkMap = dbFks.stream().collect(Collectors.toMap(IqsDbForeignKeyInfo::getId, fk -> fk));

            Set<Long> frontendFkIds = iqsDbInfoVO.getRelationList().stream()
                    .filter(fk -> fk.getId() != null)
                    .map(IqsDbForeignKeyInfoVO::getId)
                    .collect(Collectors.toSet());

            // 3.1 删除外键（DB 中存在但前端没传回来的）
            for (IqsDbForeignKeyInfo dbFk : dbFks) {
                if (!frontendFkIds.contains(dbFk.getId()) && dbFk.getFkSourceType() != 1) {
                    iqsDbForeignKeyInfoMapper.deleteById(dbFk.getId());
                    havaChangeTables.add(iqsDbTableInfoMapper.selectById(dbFk.getTableId()));
                    log.info("[updateGraph] 删除外键: fkId={}, tableId={}", dbFk.getId(), dbFk.getTableId());
                }
            }

            // 3.2 更新已存在的外键 frontendDesc
            for (IqsDbForeignKeyInfoVO fkVO : iqsDbInfoVO.getRelationList()) {
                if (fkVO.getId() != null && dbFkMap.containsKey(fkVO.getId())) {
                    IqsDbForeignKeyInfo dbFk = dbFkMap.get(fkVO.getId());
                    if (!Objects.equals(dbFk.getFrontendDesc(), fkVO.getFrontendDesc())) {
                        dbFk.setFrontendDesc(fkVO.getFrontendDesc());
                        iqsDbForeignKeyInfoMapper.updateById(dbFk);
                        havaChangeTables.add(iqsDbTableInfoMapper.selectById(dbFk.getTableId()));
                        log.info("[updateGraph] 更新外键前端描述: fkId={}, frontendDesc={}", dbFk.getId(), fkVO.getFrontendDesc());
                    }
                }
            }

            // 3.3 新增外键（没有 ID）
            for (IqsDbForeignKeyInfoVO fkVO : iqsDbInfoVO.getRelationList()) {
                if (fkVO.getId() == null) {
                    IqsDbForeignKeyInfo newFk = new IqsDbForeignKeyInfo();
                    newFk.setConstraintName(fkVO.getConstraintName());
                    newFk.setTableId(fkVO.getTableId());
                    newFk.setTableName(fkVO.getTableName());
                    newFk.setColumnName(fkVO.getColumnName());
                    newFk.setRefSchemaName(fkVO.getRefSchemaName());
                    newFk.setRefTableId(fkVO.getRefTableId());
                    newFk.setRefTableName(fkVO.getRefTableName());
                    newFk.setRefColumnName(fkVO.getRefColumnName());
                    newFk.setLineStyle("solid"); // 前端新增的是实线
                    newFk.setFrontendDesc(fkVO.getFrontendDesc());
                    newFk.setFkSourceType(2);
                    iqsDbForeignKeyInfoMapper.insert(newFk);
                    fkVO.setId(newFk.getId());
                    havaChangeTables.add(iqsDbTableInfoMapper.selectById(newFk.getTableId()));
                    log.info("[updateGraph] 新增外键: fkId={}, tableId={}", newFk.getId(), newFk.getTableId());
                }
            }

            //生成图谱版本记录
            self().genHistoryVersion(user, iqsDbInfo.getId(),oldGraphPo,2);

            doSync(iqsDbInfo, false, havaChangeTables.stream().toList(),false);
        }catch (Exception e){
            log.error("更新图信息失败: dataSourceId={}, error={}", iqsDbInfoVO.getDataSourceId(), e.getMessage(), e);
            throw new RuntimeException("更新图信息失败: " + e.getMessage(), e);
        }finally {
            if (tryLock) {
                timeoutLockManager.unlock(lockKey);
                log.info("[] 释放更新图信息锁: lockKey={}", lockKey);
            }
        }
    }

    public void doSync(IqsDbInfo iqsDbInfo, boolean all, List<IqsDbTableInfo> tableInfos,boolean iaAsync) {
        if (!all && CollectionUtils.isEmpty(tableInfos)) {
            log.warn("没有需要同步的表信息，跳过同步: dbInfo={}", JSON.toJSONString(iqsDbInfo));
            return;
        }

        List<IqsDbTableInfo> tablePoList;
        if (all) {
            tablePoList = this.iqsDbTableInfoMapper.selectList(Wrappers.lambdaQuery(IqsDbTableInfo.class)
                    .eq(IqsDbTableInfo::getDbId, iqsDbInfo.getId()));
        } else {
            tablePoList = tableInfos;
        }

        List<TableInfo> tableInfoList = new ArrayList<>();

        tablePoList.forEach(tb -> {
            //    protected String dataSourceId;
            //    protected String dataSourceName;
            //    protected String dataSourceType;
            //    protected String name;
            //    protected List<ColumnInfo> fields = new ArrayList();
            //    protected List<List<String>> data;
            //    protected List<ForeignKeyInfo> relations = new ArrayList();
            //    protected String description;
            //    protected String fkDescription;
            //    protected String alias;
            TableInfo tableInfo1 = JSON.parseObject(tb.getExtInfo(), TableInfo.class);
            tableInfo1.setDescription(getSyncTableDesc(tb));

            //处理fields
            List<ColumnInfo> fields = tableInfo1.getFields();
            List<IqsDbColumnInfo> columns = this.iqsDbColumnInfoMapper.selectList(Wrappers.lambdaQuery(IqsDbColumnInfo.class)
                    .eq(IqsDbColumnInfo::getTableId, tb.getId()));
            fields.forEach(field -> field.setDescription(
                    columns.stream().filter(c -> c.getName().equals(field.getName()))
                            .findFirst().map(DatagraphService::getSyncFieldDesc).orElse(null)
            ));

            //处理relations
            List<IqsDbForeignKeyInfo> foreignKeyInfos = this.iqsDbForeignKeyInfoMapper.selectList(Wrappers.lambdaQuery(IqsDbForeignKeyInfo.class)
                    .eq(IqsDbForeignKeyInfo::getTableId, tb.getId()));
            List<ForeignKeyInfo> relations = foreignKeyInfos.stream().map(fk -> {
                //    private String columnName;
                //    private String constraintName;
                //    private String refTableSchema;
                //    private String refTableName;
                //    private String refColumnName;
                ForeignKeyInfo foreignKeyInfo = new ForeignKeyInfo();
                foreignKeyInfo.setColumnName(fk.getColumnName());
                foreignKeyInfo.setConstraintName(fk.getConstraintName());
                foreignKeyInfo.setRefTableSchema(iqsDbInfo.getName());
                foreignKeyInfo.setRefTableName(fk.getRefTableName());
                foreignKeyInfo.setRefColumnName(fk.getRefColumnName());
                return foreignKeyInfo;
            }).toList();
            tableInfo1.setRelations(relations);

            //处理fkDescription
            tableInfo1.setFkDescription(generateForeignKeyDescription(tableInfo1.getName(), relations, iqsDbInfo.getDataSourceId()));
            tableInfoList.add(tableInfo1);
        });

        Map<String, Map<String, TableInfo>> tableInfoMap = new HashMap<>();
        tableInfoMap.put(iqsDbInfo.getDataSourceId(), new HashMap<>());
        if (CollectionUtils.isNotEmpty(tableInfoList)) {
            for (TableInfo tableInfo : tableInfoList) {
                Map<String, TableInfo> orDefault = tableInfoMap.getOrDefault(iqsDbInfo.getDataSourceId(), new HashMap<>());
                orDefault.put(tableInfo.getName(), tableInfo);
            }
            //调用MCP服务
            if (iaAsync){
                doAsync(all,tableInfoMap);
            }else {
                doSync(all, tableInfoMap);
            }
        }
    }

    public static String getSyncTableDesc(IqsDbTableInfo tb) {
        //1.优先获取表的description
        //2.如果description为空，则获取前端描述frontendDesc
        //3.如果都为空,取llm推理的desc
        String description = tb.getDescription();
        String frontendDesc = tb.getFrontendDesc();
        String llmDesc = tb.getLlmDesc();
        return description != null ? description : (frontendDesc != null ? frontendDesc : llmDesc);
    }

    public static String getSyncFieldDesc(IqsDbColumnInfo col) {
        //1.优先获取字段的description
        //2.如果description为空，则获取前端描述frontendDesc
        //3.如果都为空,取llm推理的desc
        String description = col.getDescription();
        String frontendDesc = col.getFrontendDesc();
        String llmDesc = col.getLlmDesc();
        return description != null ? description : (frontendDesc != null ? frontendDesc : llmDesc);
    }


    public String generateForeignKeyDescription(String tableName, List<ForeignKeyInfo> relations, String dataSourceId) {
        StringBuilder fkDescription = new StringBuilder();

        // Check if relations is null or empty
        if (relations == null || relations.isEmpty()) {
            fkDescription.append(String.format("%s表没有外键关联", tableName));
        } else {
            fkDescription.append(String.format("%s表总共有%d外键关联关系: \n", tableName, relations.size()));
            for (ForeignKeyInfo fkInfo : relations) {
                // Ensure no null values
                if (fkInfo.getColumnName() == null || fkInfo.getConstraintName() == null ||
                        fkInfo.getRefTableSchema() == null || fkInfo.getRefTableName() == null ||
                        fkInfo.getRefColumnName() == null) {
                    log.warn("[MySQL]:  生成外键信息不完整，跳过描述");
                    continue;
                }
                fkDescription.append(String.format(
                        "表字段(%s) 是一个外键，受%s约束，和数据源id为%s的%s表中字段%s关联.\n",
                        fkInfo.getColumnName(),
                        fkInfo.getConstraintName(),
                        dataSourceId,
                        fkInfo.getRefTableName(),
                        fkInfo.getRefColumnName()
                ));
            }
        }

        return fkDescription.toString();
    }

    public DBLogsVO syncLogs(String dataSourceId) {
        UserContext user = ContextUtils.getUserContext();
        // 查询数据库信息
        IqsDbInfo dbInfo = iqsDbInfoMapper.selectOne(
                new LambdaQueryWrapper<IqsDbInfo>()
                        .eq(IqsDbInfo::getDataSourceId, dataSourceId)
//                        .eq(IqsDbInfo::getUserId, user.getId())
        );
        if (dbInfo == null) {
            return null;
        }

        // 查询当前数据库下所有日志
        List<IqsDbLogs> logs = logsMapper.selectList(
                new LambdaQueryWrapper<IqsDbLogs>().eq(IqsDbLogs::getDbId, dbInfo.getId())
        );

        //取最大时间的一条数据
        logs.sort(Comparator.comparing(IqsDbLogs::getCreateTime));

        DBLogsVO dbLogsVO = new DBLogsVO();
        dbLogsVO.setTotal(100L);
        dbLogsVO.setCurrent(dbInfo.getBuildStatus() == 2 ? 100 : CollectionUtils.isEmpty(logs) ? 0 : Long.valueOf(logs.get(logs.size() - 1).getStage()));
        dbLogsVO.setLogList(logs);

        return dbLogsVO;
    }

    /**
     * sqlChat
     *
     * @param chartRecommendDTO
     * @return
     */
    public void chatRecommend(ChartRecommendDTO chartRecommendDTO) {
        if (chartRecommendDTO != null) {
            if (chartRecommendDTO.getSqlId() != null) {
                List<FieldOperHistory> operHistorieList = fieldOperHistoryService.listBySqlId(chartRecommendDTO.getSqlId());
                if (CollectionUtils.isNotEmpty(operHistorieList)) {
                    List<FieldOperHistory> resultList = operHistorieList.stream().filter(t -> chartRecommendDTO.getColumns().contains(t.getColumnCode())).collect(Collectors.toList());
                    chartRecommendDTO.setFieldOper(JSON.toJSONString(resultList));
                }
                QueryHistory queryHistory = qqueryHistoryMapper.selectById(chartRecommendDTO.getSqlId());
                if (queryHistory != null) {
                    chartRecommendDTO.setDataSourceId(queryHistory.getDataSourceId());
                    chartRecommendDTO.setSql(queryHistory.getSql());
                }
            }
        }
        // 提交任务
        executor.execute(() -> {
            // 线程执行的代码
            initChattRecommendPrompt();
            ChartRecommendProcessor processor = new ChartRecommendProcessor(chartRecommendDTO, sseService, qqueryHistoryMapper);
            ChatCompletionsRequest request = RagUtils.createChatRequest(ragConfig.getSetting(), chatRecommendPrompt, JSON.toJSONString(chartRecommendDTO), true);
            try {
                callLLMChatCommend(request, processor);
            } catch (Exception e) {
                log.error("调用LLM 核心接口失败", e);
            }
        });
    }

    public String callLLMChatCommend(ChatCompletionsRequest request, IChatProcessor processor) {
        if (processor == null) {
            throw new IllegalArgumentException("处理器不能为空");
        }
        Consumer<String> chatResponseHandler = jsonChunk -> {
            String content = extractChatFromJson(jsonChunk);
            if (content != null && !content.isEmpty()) {
                content = extractJsonFromResponse(content);
                processor.processCompletion(new StringBuilder(content));
            }
        };
        try {
            ragClientApi.chatCompletions(request, chatResponseHandler);
        } catch (Exception e) {
            log.error("处理Chat时异常: {}", e.getMessage(), e);
            throw new RuntimeException("处理Chat时异常", e);
        }

        return "";
    }

    public void initChattRecommendPrompt() {
        if (StringUtils.isBlank(chatRecommendPrompt)) {
            try {
                InputStream inputStream = DatagraphService.class.getClassLoader().getResourceAsStream("prompt/chat_recommend_prompt.txt");
                chatRecommendPrompt = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                log.error("chatRecommend方法，读取chat_recommend_prompt错误", e);
            }
        }
    }

    public String extractJsonFromResponse(String markdownJson) {
        return markdownJson.replace("```json", "").replace("```", "").replace("json", "");
    }

    public JSONArray getChartArray(JSONObject jsonObject) {
        if (jsonObject == null || !jsonObject.containsKey("_bodies_")) {
            return new JSONArray();
        }
        JSONArray bodies = jsonObject.getJSONArray("_bodies_");
        if (bodies.isEmpty()) {
            return new JSONArray();
        }
        JSONObject firstBody = bodies.getJSONObject(0);
        if (!firstBody.containsKey("chart")) {
            return new JSONArray();
        }
        return firstBody.getJSONArray("chart");
    }
}

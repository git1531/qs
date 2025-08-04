package com.techstar.ai.iqs.controller;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.techstar.ai.iqs.domain.entity.IqsDbInfo;
import com.techstar.ai.iqs.mapper.IqsDbInfoMapper;
import com.techstar.ai.iqs.service.DatagraphService;
import com.techstar.ai.rag.entity.response.ApiResponse;
import com.techstar.ai.rag.graphic.buss.inferDb.InferDbDeploy;
import com.techstar.ai.rag.graphic.buss.plan.DbSchemaDeploy;
import com.techstar.ai.rag.graphic.buss.text2sql.ExeSqlDeploy;
import com.techstar.ai.rag.tools.db.DbInitHandler;
import com.techstar.ai.rag.tools.db.TableInfo;
import com.techstar.itmg.dtk.dxp.context.UserContext;
import com.techstar.itmg.dtk.runtime.bean.Context;
import com.techstar.itmg.dtk.runtime.context.ContextUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * @author lilei
 * @create 2025-06-18-2025/6/18
 */
@Slf4j
@RequestMapping("/testc")
@RestController
@Tag(name = "测试接口", description = "测试接口")
public class TestController {

    @Autowired
    private DatagraphService datagraphService;

    @Autowired
    private IqsDbInfoMapper iqsDbInfoMapper;

    @PostMapping(path = "/testInitDb")
    public ApiResponse<String> testInitDb(@RequestBody Map<String, String> map) {
        ///**
        //     * 主键ID
        //     */
        //    private Long id;
        //
        //    /**
        //     * 数据源ID
        //     */
        //    private String dataSourceId;
        //
        //    /**
        //     * 数据库名称
        //     */
        //    private String name;
        //
        //    /**
        //     * 数据库连接地址
        //     */
        //    private String url;
        //
        //    /**
        //     * 数据库用户名
        //     */
        //    private String username;
        //
        //    /**
        //     * 数据库密码
        //     */
        //    private String password;
        //
        //    /**
        //     * 数据库描述信息
        //     */
        //    private String description;
        //
        //    /**
        //     * 业务类型
        //     */
        //    private String bussType;
        //
        //    /**
        //     * 数据库类型，例如 MYSQL、POSTGRES 等
        //     */
        //    private String dbType;
        //
        //    /**
        //     * 构建状态：1=构建中 2构建完成
        //     */
        //    private Integer buildStatus;
        //
        //    /**
        //     * 用户ID
        //     */
        //    private Long userId;
        String id = map.get("id");
        String url = map.get("url");
        String dbName = map.get("dbName");
        String username = map.get("username");
        String password = map.get("password");
        String bussType = map.get("bussType");
        String desc = map.get("desc");
        String dbType = map.get("dbType");
        IqsDbInfo dbInfo = new IqsDbInfo();
        dbInfo.setDataSourceId(id);
        dbInfo.setUrl(url);
        dbInfo.setName(dbName);
        dbInfo.setUsername(username);
        dbInfo.setPassword(password);
        dbInfo.setBussType(bussType);
        dbInfo.setDescription(desc);
        dbInfo.setDbType(dbType); // 确保数据库类型正确转换
        dbInfo.setBuildStatus(1); // 默认构建状态为1

//        IqsDbInfo iqsDbInfo = new IqsDbInfo();
//        iqsDbInfo.setDataSourceId(jo1.getString("id"));
//        iqsDbInfo.setUsername(jo1.getString("user"));
//        iqsDbInfo.setPassword(jo1.getString("pwd"));
//        iqsDbInfo.setUrl(jo1.getString("url"));
//        iqsDbInfo.setName(jo1.getString("dbName"));
//        iqsDbInfo.setDescription(jo1.getString("desc"));
//        iqsDbInfo.setBussType(jo1.getString("type"));
//        iqsDbInfo.setDbType(jo1.getString("dbType"));
//        iqsDbInfo.setBuildStatus(1); // 默认构建状态为1
//        iqsDbInfo.setUserId(user.getId());
        iqsDbInfoMapper.insert(dbInfo);
        UserContext user = ContextUtils.getUserContext();
        Context context = ContextUtils.getContext();

        try {
            datagraphService.initDb(dbInfo, user,null,context);
            return new ApiResponse<>(0, "Database initialized successfully", null);
        } catch (Exception e) {
            log.error("Database initialization failed: {}", e.getMessage());
            return new ApiResponse<>(-1, "Database initialization failed: " + e.getMessage(), null);
        }
    }

    //public void removeDb(Long dataSourceId) {
    @PostMapping(path = "/testRremoveDb")
    public ApiResponse<String> removeDb(@RequestBody Map<String, Long> map) {
        Long dataSourceId = map.get("dataSourceId");
        try {
            datagraphService.removeDb(dataSourceId);
            return new ApiResponse<>(0, "Database removed successfully", null);
        } catch (Exception e) {
            log.error("Database removal failed: {}", e.getMessage());
            return new ApiResponse<>(-1, "Database removal failed: " + e.getMessage(), null);
        }
    }


    //public String queryLlmDescList(SseEmitter emitter, IqsDbInfo existingDbInfo, List<TableInfo> tableInfoList)
    @PostMapping(path = "/testQueryLlmDescList")
    public ApiResponse<String> queryLlmDescList(@RequestBody Map<String, Object> map) throws SQLException {
        String dataSourceId = String.valueOf(map.get("dataSourceId"));
        IqsDbInfo iqsDbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                .eq(IqsDbInfo::getDataSourceId, dataSourceId)
        );

        DbInitHandler dbInitHandler = new DbInitHandler(datagraphService.iqsDbInfoToDbInfo(iqsDbInfo), new Consumer<DbInitHandler.StageInfo>() {
            @Override
            public void accept(DbInitHandler.StageInfo stageInfo) {
                log.info("Current stage: {}, message: {}", stageInfo.getStage(), stageInfo.getMessage());
            }
        });
        List<TableInfo> tableInfoList = dbInitHandler.queryTableInfos();
        Context context = ContextUtils.getContext();


        try {
            Map<String, DatagraphService.TableDescResult> resultMap = datagraphService.queryMdDescList(null, iqsDbInfo, tableInfoList, 30, 60,
                    context.getRequest().getCredential().getUserToken().getToken());
            log.info("Query executed successfully: {}", JSON.toJSONString(resultMap));
            return new ApiResponse<>(0, "Query executed successfully", null);
        } catch (Exception e) {
            log.error("Query execution failed: {}", e.getMessage());
            return new ApiResponse<>(-1, "Query execution failed: " + e.getMessage(), null);
        }
    }

    //testQueryLLmDbDesc
    @PostMapping(path = "/testQueryLLmDbDesc")
    public ApiResponse<String> testQueryLLmDbDesc(@RequestBody Map<String, Object> map) {
        String dataSourceId = String.valueOf(map.get("dataSourceId"));
        IqsDbInfo iqsDbInfo = iqsDbInfoMapper.selectOne(new LambdaQueryWrapper<IqsDbInfo>()
                .eq(IqsDbInfo::getDataSourceId, dataSourceId)
        );

        try {
            List<TableInfo> tableInfoList = datagraphService.queryTableInfos(dataSourceId,true);
            String lLmDbDesc = datagraphService.queryLLmDbDesc(iqsDbInfo,tableInfoList, 0,0);
            log.info("LLM DB description retrieved successfully: {}", lLmDbDesc);
            return new ApiResponse<>(0, "Table info list retrieved successfully", null);
        } catch (Exception e) {
            log.error("Failed to retrieve table info list: {}", e.getMessage(),e);
            return new ApiResponse<>(-1, "Failed to retrieve table info list: " + e.getMessage(), null);
        }
    }

    //queryInferDbDeployList
    //queryDbSchemaDeployList
    //queryExeSqlDeployList
    //testQueryDeployList
    @PostMapping(path = "/testQueryDeployList")
    public ApiResponse testQueryDeployList(@RequestBody Map<String, Object> map) {

        try {
            List<InferDbDeploy> inferDbDeploys = datagraphService.queryInferDbDeployList();
            List<DbSchemaDeploy> dbSchemaDeploys = datagraphService.queryDbSchemaDeployList();
            List<ExeSqlDeploy> exeSqlDeploys = datagraphService.queryExeSqlDeployList();

            log.info("Infer DB Deploy List: {}", JSON.toJSONString(inferDbDeploys));
            log.info("DB Schema Deploy List: {}", JSON.toJSONString(dbSchemaDeploys));
            log.info("Execute SQL Deploy List: {}", JSON.toJSONString(exeSqlDeploys));

            Map<String,Object> resultMap = Map.of(
                    "inferDbDeploys", inferDbDeploys,
                    "dbSchemaDeploys", dbSchemaDeploys,
                    "exeSqlDeploys", exeSqlDeploys
            );
            return new ApiResponse<>(0, "Query executed successfully", resultMap);
        } catch (Exception e) {
            log.error("Query execution failed: {}", e.getMessage(), e);
            return new ApiResponse<>(-1, "Query execution failed: " + e.getMessage(), null);
        }
    }

    public static void main(String[] args) {
        String org = "++知识库<tccc>：\n" +
                "组态图性能优化成果如下：\n" +
                "\n" +
                "### 加载性能优化成果\n" +
                "1. **代码构建优化**  \n" +
                "   - 构建包大小从1.5MB减小到590KB，代码覆盖率从57%提升到65%。  \n" +
                "   - 模块资源下载时间从48ms减少到15ms，脚本加载时间从47ms减少到29ms。  \n" +
                "\n" +
                "2. **图元封装优化**  \n" +
                "   - 优化`parseFromString`和`getBBox`函数调用，避免重复操作和页面重排。  \n" +
                "   - 不同用例加载时间显著减少（提升2~5倍）：  \n" +
                "     - 7000用例：20秒→4.3秒  \n" +
                "     - 5000用例：15秒→3.32秒  \n" +
                "     - 1000用例：3.64秒→1.13秒  \n" +
                "\n" +
                "### 渲染性能优化成果\n" +
                "1. **DOM结构优化**  \n" +
                "   - 减少冗余节点，DOM规模降低34%（如7000用例从72100减少到47300）。  \n" +
                "\n" +
                "2. **渲染分层优化**  \n" +
                "   - 动态与静态内容分层渲染，帧率大幅提升：  \n" +
                "     - 7000用例：1~2帧→18~22帧（提升10倍）  \n" +
                "     - 5000用例：5~6帧→24~31帧（提升4~5倍）  \n" +
                "\n" +
                "### 总结  \n" +
                "5000用例的加载时间压缩至3~5秒，显示流畅（25~30帧），整体性能提升4~5倍。  \n" +
                "（所有数据基于同一测试环境及硬件配置验证。）\n" +
                "\n" +
                "++知识库<VBI_100>：\n" +
                "根据已知信息无法回答该问题\n" +
                "\n";

        String cur = "++知识库<tccc>:  \n" +
                "组态图性能优化成果如下：\n" +
                "\n" +
                "### 加载性能优化成果\n" +
                "1. **构建优化**  \n" +
                "   - 代码分块与tree-shaking优化，构建包大小从1.5MB减小到590KB。  \n" +
                "   - 模块代码覆盖率从57%提升到65%。  \n" +
                "   - 资源下载时间从48ms减少到15ms，脚本加载时间从47ms减少到29ms。  \n" +
                "\n" +
                "2. **图元封装优化**  \n" +
                "   - 优化`parseFromString`和`getBBox`调用，避免重复操作和页面重排。  \n" +
                "   - 加载时间显著降低（以用例量级为例）：  \n" +
                "     - 7000用例：20秒→4.3秒（提升4~5倍）  \n" +
                "     - 5000用例：15秒→3.32秒（提升4~5倍）  \n" +
                "     - 1000用例：3.64秒→1.13秒（提升2~3倍）  \n" +
                "\n" +
                "### 渲染性能优化成果\n" +
                "1. **DOM结构优化**  \n" +
                "   - 减少冗余SVG元素（如`CustomLink`每图元减少1个，`Universal`每图元减少2个）。  \n" +
                "   - DOM规模减少34%（以用例量级为例）：  \n" +
                "     - 7000用例：72100→47300  \n" +
                "     - 5000用例：51100→33500  \n" +
                "\n" +
                "2. **渲染分层优化**  \n" +
                "   - 动态与静态内容分层渲染，修复逻辑BUG，减轻单帧压力。  \n" +
                "   - 帧率大幅提升（4K分辨率下）：  \n" +
                "     - 7000用例：1~2帧→18~22帧（提升10倍）  \n" +
                "     - 5000用例：5~6帧→24~31帧（提升4~5倍）  \n" +
                "     - 1000用例：24~25帧→~60帧（提升2~3倍）  \n" +
                "\n" +
                "### 总结  \n" +
                "5000用例（5000站点图元+4366动画连线）的加载时间压缩至3~5秒，显示流畅（25~30帧），综合性能提升4~5倍。  \n" +
                "（所有数据基于同一测试环境与硬件配置验证。）\n" +
                "知识库<VBI_100>:  \n" +
                "根据已知信息无法回答该问题\n";
    }

}

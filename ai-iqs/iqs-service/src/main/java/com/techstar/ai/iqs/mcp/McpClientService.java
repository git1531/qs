package com.techstar.ai.iqs.mcp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.techstar.ai.iqs.dto.OriginalQueryDataDTO;

import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class McpClientService {

    @Autowired
    List<McpAsyncClient> mcpAsyncClients;

    public Object queryOdsTable() {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "queryOdsTableFromDatabases",
                Map.of());
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }
        return obj;
    }

    public Object queryPageData(OriginalQueryDataDTO originalQueryDataDTO) {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "queryPageFromDatabase",
                Map.of("arg0", originalQueryDataDTO.getTable(), "arg1", originalQueryDataDTO.getDataSourceId(), "arg2", originalQueryDataDTO.getCurrent(), "arg3", originalQueryDataDTO.getSize()));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }

        return obj;
    }

    public Object queryAllDatabases() {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "queryAllDatabases",
                Map.of());
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }

        return obj;
    }

    public Object dataSourceInit(String json) {
        Object obj = null;
        CallToolRequest request = new CallToolRequest(
                "dataSourceInit",
                Map.of("arg0", json));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
        }
        return obj;
    }

    /**
     * 存放sql信息
     */
    public Object putSqlInfo(String data) {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "putSqlInfo",
                Map.of("arg0", data));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }

        return obj;
    }

    /**
     * 通过sqlId调用服务查询数据
     */
    public Object queryDataBySqlId(String sqlId, String chatId, int current, int size) {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "queryDataBySqlId",
                Map.of("arg0", sqlId, "arg1", chatId, "arg2", current, "arg3", size));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }

        return obj;
    }
    
    /**
     * 通过sql调用服务查询数据
     */
    public Object queryDataBySql(String dataSourceId, String sql, int current, int size) {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "queryDataBySql",
                Map.of("arg0", dataSourceId, "arg1", sql, "arg2", "", "arg3", current, "arg4", size));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }

        return obj;
    }
    
    /**
     * 通过问题组装SQL
     */
    public Object produceSql (String dataBase, String question, String wordEntry) {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "produceSql",
                Map.of("arg0", dataBase, "arg1", question, "arg2", wordEntry));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }
        return obj;
    }
    
    /**
     * 通过问题组装SQL
     */
    public Object produceSql2 (String dataBase, String question, String wordEntry) {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "produceSql2",
                Map.of("arg0", dataBase, "arg1", question, "arg2", wordEntry));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }
        return obj;
    }
    
    /**
     * 临时查询聚合SQL，这个接口以后会去掉
     */
    public Object produceSql3 (String dataBase, String question, String wordEntry) {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "produceSql3",
                Map.of("arg0", dataBase, "arg1", question, "arg2", wordEntry));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }
        return obj;
    }
    
    /**
     * 临时查询聚合SQL，这个接口以后会去掉
     */
    public Object produceSql4 (String dataBase, String question, String wordEntry) {
        Object obj = new ArrayList<>();
        CallToolRequest request = new CallToolRequest(
                "produceSql4",
                Map.of("arg0", dataBase, "arg1", question, "arg2", wordEntry));
        //直接调用mcp服务
        CallToolResult callToolResult = mcpAsyncClients.get(0).callTool(request).block();
        if (!callToolResult.isError()) {
            obj = callToolResult.content().get(0);
            return obj;
        }
        return obj;
    }

}

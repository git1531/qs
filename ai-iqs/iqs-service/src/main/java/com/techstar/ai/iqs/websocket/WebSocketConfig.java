package com.techstar.ai.iqs.websocket;

import com.techstar.ai.iqs.agent.AgentQuery;
import com.techstar.ai.iqs.agent.AgentSummary;
import com.techstar.ai.iqs.chat.service.ChatService;
import com.techstar.ai.iqs.config.RagConfig;
import com.techstar.ai.iqs.mcp.McpClientService;
import com.techstar.ai.iqs.service.DatagraphService;
import com.techstar.ai.iqs.websocket.server.WebSocketAuthInterceptor;
import com.techstar.ai.iqs.websocket.server.WebSocketHandler;
import com.techstar.itmg.dtk.extend.comm.base.container.CommContextContainer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket配置类
 */
@Slf4j
@Configuration
public class WebSocketConfig implements WebSocketConfigurer {
    @Value("${itmg.websocket.prefix:/ws/**}")
    private String wsPrefix;
    @Autowired
    private RagConfig ragConfig;
    @Autowired
    private AgentQuery agentQuery;
    @Autowired
    private AgentSummary agentSummary;
    @Autowired
    private McpClientService mcpClientService;
    @Autowired
    private ApplicationContext applicationContext;
    @Autowired
    private DatagraphService datagraphService;
    @Autowired
    private ChatService chatService;
    /**
     * bean注册：会自动扫描带有@ServerEndpoint注解声明的Websocket Endpoint(端点)，注册成为Websocket bean。
     * 要注意，如果项目使用外置的servlet容器，而不是直接使用springboot内置容器的话，就不要注入ServerEndpointExporter，因为它将由容器自己提供和管理。
     */
    @Override
    @SuppressWarnings("SpringConfigurationProxyMethods")
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        CommContextContainer contextContainer = applicationContext.getBean(CommContextContainer.class);
        WebSocketHandler webSocketHandler = new WebSocketHandler(chatService, agentQuery, mcpClientService, agentSummary, datagraphService);
        registry.addHandler(webSocketHandler, wsPrefix)
                .addInterceptors(new WebSocketAuthInterceptor(contextContainer)).setAllowedOrigins("*");
        System.err.println("iqs-server registerWebSocketHandlers: " + wsPrefix);
    }

}

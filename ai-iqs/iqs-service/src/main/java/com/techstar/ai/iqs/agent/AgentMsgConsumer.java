package com.techstar.ai.iqs.agent;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.UUID;
import java.util.function.Consumer;

@Slf4j
@Data
public class AgentMsgConsumer implements Consumer<String> {


    private SseEmitter emitter;
    private WebSocketSession session;

    private StringBuilder buffer = new StringBuilder();
    public AgentMsgConsumer() {
    }
    public AgentMsgConsumer(SseEmitter sseEmitter) {
        this.emitter = sseEmitter;
    }

    public AgentMsgConsumer(WebSocketSession session) {
        this.session = session;
    }
    
    @Override
    public void accept(String msg) {
        try {
            if (emitter != null) {
            	emitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(msg));
            }
            if(session != null) {
                session.sendMessage(new TextMessage(msg));
            }
            buffer.append(msg).append("$$$#$$$");
        }catch (Exception e){
            log.error("发送事件失败: msg={}, error={}", msg, e.getMessage(),e);
        }
    }
}

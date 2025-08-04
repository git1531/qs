package com.techstar.ai.iqs.agent;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@Slf4j
@Getter
public class MsgConsumer implements Consumer<MsgVo> {
    private SseEmitter emitter;
    private WebSocketSession session;
    private StringBuilder buffer = new StringBuilder();
    @Setter
    private Consumer<String> onComplete;
    @Setter
    private Consumer<String> onMessage;

    public MsgConsumer() {

    }

    public MsgConsumer(SseEmitter sseEmitter) {
        this(null, sseEmitter, null);
    }

    public MsgConsumer(WebSocketSession session) {
        this(session, null, null);
    }

    public MsgConsumer(WebSocketSession session, SseEmitter sseEmitter, Consumer<String> onComplete) {
        this.session = session;
        this.emitter = sseEmitter;
        this.onComplete = onComplete;
    }

    @Override
    public void accept(MsgVo msgVo) {
        String data = msgVo.getData();
        try {
            if (Objects.nonNull(onMessage)) {
                onMessage.accept(data);
            }
            if (Objects.nonNull(emitter)) {
                emitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name(msgVo.getEvent()).data(data));
            }
            if (Objects.nonNull(session)) {
                session.sendMessage(new TextMessage(msgVo.getData()));
            }
            buffer.append(data).append("$$$#$$$");
        } catch (Exception e) {
            log.error("发送事件失败: msg={}, error={}", data, e.getMessage(), e);
        }
    }

    public void complete() {
        if (Objects.nonNull(emitter)) {
            emitter.complete();
        }
        if (Objects.nonNull(onComplete)) {
            onComplete.accept(buffer.toString());
            buffer.setLength(0);
        }
    }

    public String reset() {
        String result = buffer.toString();
        buffer.setLength(0);
        return result;
    }
}

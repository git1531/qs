package com.techstar.ai.iqs.query.sse;

import java.util.Map;
import java.util.Timer;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;

import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@EnableScheduling
public class SseService {
	// 存储所有连接的客户端
	private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();
	// 消息队列（线程安全）
	private final BlockingQueue<Message> messageQueue = new LinkedBlockingQueue<>();

	/**
	 * 创建SSE连接
	 */
	public SseEmitter subscribe(String clientId) {
		SseEmitter emitter = new SseEmitter(Long.MAX_VALUE); // 无超时限制
		emitters.put(clientId, emitter);

		emitter.onCompletion(() -> {
			log.error("onCompletion,clientId = " + clientId);
			emitters.remove(clientId);
		});
		emitter.onTimeout(() -> {
			log.error("onTimeout,clientId = " + clientId);
			emitters.remove(clientId);
		});
		emitter.onError(e -> {
			log.error("onError错误, clientId = " + clientId, e);
			emitters.remove(clientId);
		});
		send(emitter, "{}");
		return emitter;
	}
	
	/**
	 * 直接发送消息
	 */
	public Boolean send(SseEmitter emitter, String text) {
		Boolean result = false;
		try {
			if (emitter != null) {
				emitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message").data(text));
			}
			result = true;
		} catch (Exception e) {
			log.error("错误", e);
			emitter.completeWithError(e);
		} 
		return result;
	}
	
	/**
	 * 发送消息到队列
	 */
	public void sendToQueue(String chatId, String text) {
		Message message = new Message();
		message.setChatId(chatId);
		message.setText(text);
		messageQueue.offer(message);
	}

	/**
	 * 从队列推送消息到所有客户端
	 */
	@Scheduled(fixedRate = 500)
	public void pushMessages() {
		while (!messageQueue.isEmpty()) {
			Message message = messageQueue.poll();
			SseEmitter emitter = null;
			try {
				emitter = emitters.get(message.getChatId());
				if (emitter != null) {
					emitter.send(SseEmitter.event().id(UUID.randomUUID().toString()).name("message")
							.data(message.getText()));
				}
			} catch (Exception e) {
				emitter.completeWithError(e);
				emitters.remove(message.getChatId());
			}
		}
	}

	public SseEmitter getSseEmitter(String clientId) {
		return emitters.get(clientId);
	}

	public SseEmitter getFirstSseEmitter() {
		return emitters.values().stream().findFirst().orElse(null);
	}

	@Setter
	@Getter
	public static class Message {

		private String chatId;
		private String text;

	}

}

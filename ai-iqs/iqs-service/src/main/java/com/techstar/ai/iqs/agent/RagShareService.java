package com.techstar.ai.iqs.agent;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.techstar.ai.rag.api.RagClientApi;
import com.techstar.ai.rag.entity.request.ChatCompletionsRequest;
import com.techstar.ai.rag.entity.request.KnowledgeBaseChatRequest;
import com.techstar.ai.rag.processor.IChatProcessor;
import com.techstar.ai.rag.service.BaseSharerService;

import lombok.extern.slf4j.Slf4j;

/**
 * 提供对RAG-API一些通用调用流程封装
 */

@Slf4j
public class RagShareService extends BaseSharerService {

//    @Autowired
//    private RagClientApi ragClientApi;

    public RagShareService(RagClientApi ragClientApi) {
        super(ragClientApi);
    }

    public RagShareService(RagClientApi ragClientApi, boolean printToken) {
        super(ragClientApi, printToken);
    }

    public CompletableFuture<String> callKbChatCore(KnowledgeBaseChatRequest request, IChatProcessor processor, SseEmitter emitter, boolean isComplete ) {
        StringBuilder buffer = new StringBuilder();
        int keepBufferSize = -1;
        if(processor != null)
            keepBufferSize = processor.keepBufferSize();

        // 标记是否是首次响应（包含docs）
        final boolean[] isFirstResponse = {true};
        int finalKeepBufferSize = keepBufferSize;
        Consumer<String> ragResponseHandler = new Consumer<>() {
            @Override
            public void accept(String jsonChunk) {
                try {
                    // 解析JSON并提取content
                    String content =extractContentFromJson(processor, jsonChunk, isFirstResponse);
                    if (content != null && !content.isEmpty()) {
                        buffer.append(content);

                        if(processor!=null){
                            String converted_content = processor.processStream(content, buffer);
                            System.out.print( converted_content);
                            if(converted_content!=null && !converted_content.isEmpty() && emitter!=null) {
                                emitter.send(SseEmitter.event()
                                        .data(converted_content)
                                        .id(UUID.randomUUID().toString()));
                            }
                        } else {
                            // 通过SSE发送content到前端
                            System.out.print(content);
                            if( emitter!=null) {
                                emitter.send(SseEmitter.event()
                                        .data(content)
                                        .id(UUID.randomUUID().toString()));
                            }
                        }

                        // 缓冲区超过一定大小则裁剪
                        if ( finalKeepBufferSize >0 && buffer.length() > (finalKeepBufferSize*2)) {
                            buffer.delete(0, buffer.length() - finalKeepBufferSize);
                        }
                    }
                } catch (Exception e) {
                    log.error("获取KbChat数据chunk时异常: {}", e.getMessage());
                    if(processor!=null)
                        processor.processException(e);
                }
            }
        };

        // 处理连接中断
        if(isComplete && emitter!=null) {
            emitter.onCompletion(() -> log.info("[RAG]: KbChat SSE完成."));
            emitter.onError((e) -> log.error("[RAG]: kbChat SSE发生错误: " + e.getMessage()));
            emitter.onTimeout(() -> log.warn("[RAG]: KbChat SSE 超时."));
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                ragClientApi.knowledgeBaseChat(request, ragResponseHandler);
                String result = "";
                if(processor != null){
                    result =  processor.processCompletion(buffer);
                    if(result!=null && !result.isEmpty() && emitter!=null ){
                        emitter.send(SseEmitter.event()
                                .data(result)
                                .id(UUID.randomUUID().toString()));
                    }
                }

                if(isComplete && emitter != null)
                    emitter.complete();

                return result != null ? result : "";
            } catch (Exception e) {
                if(emitter!=null)
                    emitter.completeWithError(e);
            }
            return "";
        });
    }

    public CompletableFuture<String> callLLMChatCore(ChatCompletionsRequest request, IChatProcessor processor, SseEmitter emitter, boolean isComplete) {
        StringBuilder dataBuffer = new StringBuilder();
        int keepBufferSize = -1;
        if(processor != null)
            keepBufferSize = processor.keepBufferSize();
        int finalKeepBufferSize = keepBufferSize;

        Consumer<String> chatResponseHandler = jsonChunk -> {
            try {
                // 解析JSON并提取content
                String content = extractChatFromJson(jsonChunk);
                if (content != null && !content.isEmpty()) {
                    dataBuffer.append(content);

                    if(processor!=null){
                        String converted_content = processor.processStream(content, dataBuffer);
                        System.out.print(converted_content);
                        if(converted_content!=null && !converted_content.isEmpty() && emitter!=null) {
                            emitter.send(SseEmitter.event()
                                    .data(converted_content)
                                    .id(UUID.randomUUID().toString()));
                        }
                    } else {
                        System.out.print(content);
                        // 通过SSE发送content到前端
                        if(emitter!=null) {
                            emitter.send(SseEmitter.event()
                                    .data(content)
                                    .id(UUID.randomUUID().toString()));
                        }
                    }

                    // 缓冲区超过一定大小则裁剪
                    if ( finalKeepBufferSize >0 && dataBuffer.length() > (finalKeepBufferSize*2)) {
                        dataBuffer.delete(0, dataBuffer.length() - finalKeepBufferSize);
                    }
                }

            } catch (Exception e) {
                log.error("获取Chat数据chunk时异常: {}", e.getMessage());
                if(processor!=null)
                    processor.processException(e);
            }
        };

        // 处理连接中断
        if(isComplete && emitter!=null) {
            emitter.onCompletion(() -> log.info("[RAG]: Chat SSE完成."));
            emitter.onError((e) -> log.error("[RAG]: Chat SSE发生错误: " + e.getMessage()));
            emitter.onTimeout(() -> log.warn("[RAG]: Chat SSE 超时."));
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                ragClientApi.chatCompletions(request, chatResponseHandler);
                String result = "";
                if(processor != null){
                    result =  processor.processCompletion(dataBuffer);
                    if(result!=null && !result.isEmpty() && emitter!=null){
                        emitter.send(SseEmitter.event()
                                .data(result)
                                .id(UUID.randomUUID().toString()));
                    }
                }

                if(isComplete && emitter != null)
                    emitter.complete();

                return result != null ? result : "";
            } catch (Exception e) {
                if(emitter!=null)
                    emitter.completeWithError(e);
            }
            return "";
        });
    }

    public CompletableFuture<String> batchCallLLMChatCore(List<ChatCompletionsRequest> requests, IChatProcessor processor, SseEmitter emitter, boolean isComplete) {
        StringBuilder dataBuffer = new StringBuilder();
        StringBuilder stageBuffer = new StringBuilder();


        int keepBufferSize = -1;
        if(processor != null)
            keepBufferSize = processor.keepBufferSize();
        int finalKeepBufferSize = keepBufferSize;

        Consumer<String> chatResponseHandler = jsonChunk -> {
            try {
                // 解析JSON并提取content
                String content = extractChatFromJson(jsonChunk);
                System.out.print(content);
                if (content != null && !content.isEmpty()) {
                    dataBuffer.append(content);
                    stageBuffer.append(content);

                    if(processor!=null){
                        String converted_content = processor.processStream(content, stageBuffer);
                        if(converted_content!=null && !converted_content.isEmpty() && emitter!=null) {
                            emitter.send(SseEmitter.event()
                                    .data(converted_content)
                                    .id(UUID.randomUUID().toString()));
                        }
                    } else {
                        // 通过SSE发送content到前端
                        if(emitter!=null) {
                            emitter.send(SseEmitter.event()
                                    .data(content)
                                    .id(UUID.randomUUID().toString()));
                        }
                    }

                    // 缓冲区超过一定大小则裁剪
                    if ( finalKeepBufferSize >0 && dataBuffer.length() > (finalKeepBufferSize*2)) {
                        dataBuffer.delete(0, dataBuffer.length() - finalKeepBufferSize);
                    }
                }

            } catch (Exception e) {
                log.error("获取Chat数据chunk时异常: {}", e.getMessage());
            }
        };

        // 处理连接中断
        if(isComplete && emitter!=null) {
            emitter.onCompletion(() -> log.info("[RAG]: Chat SSE完成."));
            emitter.onError((e) -> log.error("[RAG]: Chat SSE发生错误: " + e.getMessage()));
            emitter.onTimeout(() -> log.warn("[RAG]: Chat SSE 超时."));
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                String result = "";
                for(int idx=0; idx<requests.size(); idx++){
                    ChatCompletionsRequest request = requests.get(idx);
                    ragClientApi.chatCompletions(request, chatResponseHandler);
                    if(processor != null){
                        if(idx<requests.size()-1){
                            result =processor.processStage(stageBuffer);
                            stageBuffer.setLength(0);
                        }else {
                            processor.processStage(stageBuffer);
                            result = processor.processCompletion(dataBuffer);
                        }

                        if(result!=null && !result.isEmpty() && emitter!=null){
                            emitter.send(SseEmitter.event()
                                    .data(result)
                                    .id(UUID.randomUUID().toString()));
                        }
                    }
                }

                if(isComplete && emitter != null)
                    emitter.complete();

                return result != null ? result : "";
            } catch (Exception e) {
                if(emitter!=null)
                    emitter.completeWithError(e);
            }
            return "";
        });
    }


}

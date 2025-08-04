package com.techstar.ai.iqs.controller;

import com.techstar.ai.iqs.query.sse.SseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/sse")
public class SseController {

    @Autowired
    private SseService sseService;

    @RequestMapping(value = "/connect/{id}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public @ResponseBody SseEmitter stream(@PathVariable("id") String id) {
        return sseService.subscribe(id);
    }

    @PostMapping("/send")
    public void sendMessage(@RequestBody SseService.Message message) {
        sseService.sendToQueue(message.getChatId(), message.getText());
        sseService.pushMessages();
    }
}

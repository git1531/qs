//package com.techstar.ai.iqs.query.sse;
//import org.springframework.http.MediaType;
//import org.springframework.web.bind.annotation.PathVariable;
//import org.springframework.web.bind.annotation.PostMapping;
//import org.springframework.web.bind.annotation.RequestBody;
//import org.springframework.web.bind.annotation.RequestMapping;
//import org.springframework.web.bind.annotation.ResponseBody;
//import org.springframework.web.bind.annotation.RestController;
//import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
//
//import com.techstar.ai.iqs.query.sse.SseService.Message;
//
//@RestController
//@RequestMapping("/system")
//public class SseController {
//	
//    private final SseService sseService;
//
//    public SseController(SseService sseService) {
//        this.sseService = sseService;
//    }
//
//    @RequestMapping(value = "/sse/{id}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
//    public @ResponseBody SseEmitter stream(@PathVariable("id") String id) {
//        return sseService.subscribe(id);
//    }
//
//    @PostMapping("/send")
//    public void sendMessage(@RequestBody Message message) {
//        sseService.sendToQueue(message.getChatId(), message.getText());
//        sseService.pushMessages();
//    }
//    
//}

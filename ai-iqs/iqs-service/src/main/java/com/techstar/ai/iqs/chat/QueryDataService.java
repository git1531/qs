//package com.techstar.ai.iqs.chat;
//
//import java.io.IOException;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.Map;
//import java.util.concurrent.ConcurrentHashMap;
//
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Service;
//
//import com.techstar.ai.iqs.query.bean.QueryObject;
//import com.techstar.ai.iqs.query.sse.SseService;
//
//import lombok.extern.slf4j.Slf4j;
//
//@Slf4j
//@Service
//public class QueryDataService {
//	
//	@Autowired
//	private SseService sseService;
//	
//	public String query (QueryObject queryObject) {
//        String userPrompt = "";
//        try {
//            userPrompt = ResourceFileUtils.renderTemplate("query.txt");
//            long s1 = userPrompt.length();
//            userPrompt = userPrompt.replace("{data_flag_}", "sds");
//            userPrompt = userPrompt.replace("{data_question_}", queryObject.getQuestion());
//            long s2 = userPrompt.length();
//        } catch (IOException e) {
//            log.error("错误", e);
//        }
//        StringBuffer chartInfo = new StringBuffer("");
//        Map<String, Integer> map = new ConcurrentHashMap<>();
//        map.put("sceneFlag", 0);
//        map.put("i", 0);
//        List<String> whiteIdList = new ArrayList<>();
//        sseService.sendToQueue(queryObject.getChatId(), "<findChartInfo_begin__>" + "1ssd" + "<findChartInfo_end__>");
//        return "查询成功";
//    }
//
//}

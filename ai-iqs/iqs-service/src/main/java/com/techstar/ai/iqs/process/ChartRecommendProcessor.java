package com.techstar.ai.iqs.process;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.techstar.ai.iqs.dto.ChartRecommendDTO;
import com.techstar.ai.iqs.entity.QueryHistory;
import com.techstar.ai.iqs.mapper.QueryHistoryMapper;
import com.techstar.ai.iqs.query.sse.SseService;
import com.techstar.ai.rag.processor.ChainBufferProcessor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.StringReader;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Slf4j
public class ChartRecommendProcessor extends ChainBufferProcessor {

    private static final JsonFactory jsonFactory = new JsonFactory();
    private StringBuilder partialJson = new StringBuilder();
    private Set<String> setId = new HashSet<>();
    private ChartRecommendDTO chartRecommendDTO;
    private SseService sseService;
    private QueryHistoryMapper  queryHistoryMapper;

    public ChartRecommendProcessor() {}

    public ChartRecommendProcessor(ChartRecommendDTO chartRecommendDTO, SseService sseService, QueryHistoryMapper queryHistoryMapper) {
        super();
        this.chartRecommendDTO = chartRecommendDTO;
        this.sseService = sseService;
        this.queryHistoryMapper = queryHistoryMapper;
    }

    @SneakyThrows
    @Override
    public String processCompletion(StringBuilder buffer) {
        if (buffer != null && buffer.length() > 0) {
            parseAndExtractChartObjects(buffer.toString());
        }
        return null;
    }

    /**
     * 将传入的字符串片段进行流式解析，提取 chart 数组中的每个对象
     */
    private void parseAndExtractChartObjects(String chunk) throws IOException {
        partialJson.append(chunk);
        try (JsonParser parser = jsonFactory.createParser(new StringReader(partialJson.toString()))) {
            boolean inChartArray = false;
            int objectDepth = 0;
            StringBuilder currentObject = null;
            while (parser.nextToken() != null) {
                JsonToken token = parser.currentToken();
                // 1. 找到 "chart" 字段并进入数组
                if (!inChartArray && token == JsonToken.FIELD_NAME && "chart".equals(parser.getCurrentName())) {
                    parser.nextToken(); // START_ARRAY
                    inChartArray = true;
                    continue;
                }
                if (inChartArray) {
                    // 2. 开始一个新对象
                    if (token == JsonToken.START_OBJECT) {
                        if (objectDepth == 0) {
                            currentObject = new StringBuilder("{");
                        } else {
                            currentObject.append("{");
                        }
                        objectDepth++;
                        continue;
                    }

                    // 3. 结束一个对象
                    if (token == JsonToken.END_OBJECT) {
                        currentObject.append("},");
                        objectDepth--;
                        if (objectDepth == 0 && currentObject != null) {
                            String completeObject = currentObject.toString();
                            handleChartObject(completeObject);
                            currentObject = null;
                        }
                        continue;
                    }
                    // 4. 拼接内容（包括字段名、值、逗号等）
                    if (currentObject != null) {
                        String text = parser.getText();
                        if (text != null) {
                            getValue(currentObject, token, parser);
                        }
                    }
                }
            }
            // 5. 截取已处理的部分，保留未处理内容
            long processedOffset = parser.getTokenLocation().getCharOffset();
            if (processedOffset > 0 && processedOffset < partialJson.length()) {
                partialJson.delete(0, (int) processedOffset);
            }
        } catch (Exception e) {
        }
    }

    public String getValue(StringBuilder currentObject,JsonToken token,JsonParser parser) throws IOException {
        if (currentObject != null) {
            switch (token) {
                case FIELD_NAME:
                    // 字段名需加双引号
                    currentObject.append("\"").append(parser.getCurrentName()).append("\":");
                    break;
                case START_ARRAY:
                    currentObject.append("[");
                    break;
                case END_ARRAY:
                    currentObject.append("],");
                    break;
                case VALUE_STRING:
                    // 字符串值需加双引号
                    currentObject.append("\"").append(parser.getText()).append("\"").append(",");
                    break;

                case VALUE_NUMBER_INT:
                case VALUE_NUMBER_FLOAT:
                    // 数值不加引号
                    currentObject.append(parser.getNumberValue()).append(",");
                    break;

                case VALUE_TRUE:
                case VALUE_FALSE:
                    // 布尔值直接拼接
                    currentObject.append(parser.getText()).append(",");
                    break;

                case VALUE_NULL:
                    // null 直接拼接
                    currentObject.append("null").append(",");
                    break;
                default:
                    // 其他 Token（如 START_OBJECT 等）已由其他逻辑处理
                    break;
            }
        }
        return currentObject.toString();
    }

    /**
     * 处理一个完整的 chart 对象
     */
    private void handleChartObject(String chartJson) {
        String charJson = chartJson.replace(",}","}").replace(",]","]");
        JSONObject jsonObject =  JSONObject.parseObject(charJson);
        String id = jsonObject.getString("id");
        if(!setId.contains(id)){
            saveQueryHistory(jsonObject);
            log.info("推荐图表返回的数据:{}",jsonObject);
            setId.add(id);
            try {
                sseService.getSseEmitter(chartRecommendDTO.getChatId()).send(jsonObject.toJSONString());
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public static void main(String[] args) {
        String str="{\"id\":\"1a2b3c4d-5e6f-7g8h-9i10-j11k12l13m14\",\"chartType\":\"bar\",\"text\":\"学生各科目成绩对比\",\"option\":{\"xAxis\":{\"type\":\"category\",\"data\":[\"物理\",\"生物\",\"语文\",\"地理\",\"化学\"]},\"yAxis\":{\"type\":\"value\",\"name\":\"分数\"},\"series\":[{\"data\":[86,68,72,74,98],\"type\":\"bar\",\"name\":\"张佳\"}]},\"rows\":{\"code\":\"subject\"},\"values\":[{\"code\":\"score\"}]}";
        JSONObject jsonObject = JSON.parseObject(str);
        System.out.println(jsonObject);
    }

    public void saveQueryHistory(JSONObject jsonObject) {
        String sql = jsonObject.getString("sql");
        String title = jsonObject.getString("text");
        QueryHistory queryHistory = new QueryHistory();
        queryHistory.setChatId(chartRecommendDTO.getChatId());
        queryHistory.setQuestion(chartRecommendDTO.getQuestion());
        queryHistory.setBeginTime(LocalDateTime.now());
        queryHistory.setEndTime(LocalDateTime.now());
        queryHistory.setSql(sql);
        queryHistory.setTitle(title);
        queryHistory.setDataSourceId(chartRecommendDTO.getDataSourceId());
        queryHistory.setType("2");
        queryHistoryMapper.insert(queryHistory);
        jsonObject.put("sqlId",queryHistory.getId());
    }
}

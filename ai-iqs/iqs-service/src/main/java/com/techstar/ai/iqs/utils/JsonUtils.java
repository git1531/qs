package com.techstar.ai.iqs.utils;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

@Slf4j
public class JsonUtils {
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static String resultHolder; // 用于暂存结果

    static {
        objectMapper.configure(JsonParser.Feature.ALLOW_UNQUOTED_FIELD_NAMES, false); // 禁用未加引号的字段名
        objectMapper.configure(JsonParser.Feature.ALLOW_SINGLE_QUOTES, false);        // 禁用单引号
        objectMapper.configure(JsonParser.Feature.INCLUDE_SOURCE_IN_LOCATION, true);
        objectMapper.enable(SerializationFeature.INDENT_OUTPUT)  // 启用缩进
                .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
    }

    public static List<String> convertToJsonSet(StringBuilder dataBuffer) {
        List<String> completedJsons = new ArrayList<>();
        List<String> jsonLines = new ArrayList<>();
        boolean isJsonStarted = false;
        try {
            String[] lines = dataBuffer.toString().split("\n");
            for (String line : lines) {
                // 检查是否包含 ```json 标记（忽略大小写）
                boolean isJsonMarker = line.trim().toLowerCase().contains("```json");
                if (isJsonMarker && isJsonStarted) {
                    // 结束上一个 JSON
                    String cJson = completeJson(jsonLines);
                    completedJsons.add(cJson);
                    jsonLines.clear();
                } else if (isJsonMarker) {
                    // 开始新的 JSON
                    isJsonStarted = true;
                } else if (isJsonStarted) {
                    // 收集 JSON 行
                    if (!line.contains("```")) {
                        jsonLines.add(line);
                    }
                }
            }

            if (!jsonLines.isEmpty()) {
                String cJson = completeJson(jsonLines);
                completedJsons.add(cJson);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        return completedJsons;
    }

    public static String completeJson(List<String> jsonLines) {
        if (!jsonLines.isEmpty()) {
            // 拼接所有行，去除末尾多余换行
            String json = String.join("", jsonLines).trim();
            if (!json.isEmpty()) {
                return json;
            }
        }
        return null;
    }

}

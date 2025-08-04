package com.techstar.ai.iqs.process;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.techstar.ai.iqs.utils.JsonUtils;
import com.techstar.ai.rag.processor.ChainBufferProcessor;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.function.Consumer;

//推理外键关系
@Slf4j
public class TableDescProcessor extends ChainBufferProcessor {

    private final Consumer<StageInfo> stageCallback;

    private final Integer total;

    private int currentStage = 1;

    public TableDescProcessor(int total,Consumer<StageInfo> stageCallback) {
        this.stageCallback = stageCallback;
        this.total = total;
    }

    @Override
    public String processCompletion(StringBuilder buffer) {
        List<String> tableJsons = JsonUtils.convertToJsonSet(lastResult);
        stageCallback.accept(new StageInfo(100, String.format("推理数据库描述完成, 共计[%d]张表", tableJsons.size())));
        return JSON.toJSONString(tableJsons);
    }

    @Override
    public void processException(Exception ex) {
        super.processException(ex);
    }

    @Override
    public String processStage(StringBuilder buffer) {
        String processStage = super.processStage(buffer);
        if (StringUtils.isNotBlank(buffer)){
            List<String> strings = JsonUtils.convertToJsonSet(buffer);
            JSONObject jsonObject = JSON.parseObject(strings.get(0));
            Object table_name = jsonObject.get("table_name");
            //生成表与字段描述信息
            stageCallback.accept(new StageInfo(currentStage * 100 / total, String.format("推理表[%s]的描述信息", table_name)));
            currentStage++;
        }

        return processStage;
    }

    @AllArgsConstructor
    @Setter
    @Getter
    public static class StageInfo {
        private int stage;
        private String message;
    }
}

package com.techstar.ai.iqs.process;

import com.techstar.ai.iqs.utils.JsonUtils;
import com.techstar.ai.rag.processor.ChainBufferProcessor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

//推理外键关系
@Slf4j
public class DbForeignRelationProcessor extends ChainBufferProcessor {

    @Override
    public String processCompletion(StringBuilder buffer) {
        List<String> tableJsons = JsonUtils.convertToJsonSet(buffer);
        return tableJsons.get(0);  //理论上只有1个
    }

    @Override
    public void processException(Exception ex) {
        super.processException(ex);
    }
}

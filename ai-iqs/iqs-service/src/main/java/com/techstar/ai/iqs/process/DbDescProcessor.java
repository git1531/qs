package com.techstar.ai.iqs.process;

import com.techstar.ai.rag.processor.ChainBufferProcessor;

/**
 * @author lilei
 * @create 2025-07-09-2025/7/9
 */
public class DbDescProcessor extends ChainBufferProcessor {
    @Override
    public String processCompletion(StringBuilder buffer) {
        return buffer.toString();
    }
}

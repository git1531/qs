package com.techstar.ai.iqs.config;

import com.techstar.ai.rag.config.RagConnConfig;
import com.techstar.ai.rag.config.RagModelConfig;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "rag")
@Data
public class RagConfig {
    private RagConnConfig conn;
    private RagModelConfig setting;

    public RagConfig(){
        setting = new RagModelConfig();
    }
}

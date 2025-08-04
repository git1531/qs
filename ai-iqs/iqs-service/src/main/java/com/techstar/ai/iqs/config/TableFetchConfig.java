package com.techstar.ai.iqs.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.techstar.ai.iqs.mapper.IqsDbInfoMapper;
import com.techstar.ai.iqs.service.TableFetcherService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TableFetchConfig {

    @Autowired
    private IqsDbInfoMapper iqsDbInfoMapper;

    @Bean
    public TableFetcherService tableFetcherService() {
        TableFetcherService tableFetcherService = new TableFetcherService(iqsDbInfoMapper);
        return tableFetcherService;
    }
}

package com.techstar.ai.iqs;

import com.techstar.ai.suggest.common.jdbc.DatasourceFetcher;
import com.techstar.itmg.dtk.extend.comm.starter.annotation.EnableWebsocket;
import com.techstar.itmg.dtk.extend.dataauth.starter.annotation.EnableJpaDataAuth;
import com.techstar.itmg.dtk.extend.dataauth.starter.annotation.EnableMpsDataAuth;
import com.techstar.itmg.dtk.extend.ipmq.starter.annotation.EnableIpmq;
import com.techstar.itmg.dtk.extend.rcontext.EnableRContext;
import com.techstar.itmg.dtk.extend.tenant.starter.annotation.EnableJpaTenantDataSource;
import com.techstar.itmg.dtk.jasypt.config.EnableJasyptConfiguration;
import com.techstar.itmg.dtk.web.application.config.DtkDefaultConfig;
import jakarta.annotation.Resource;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@EnableRContext
@EnableWebsocket
@EnableIpmq
@EnableJpaDataAuth
@EnableMpsDataAuth
@EnableJasyptConfiguration
@SpringBootApplication
@EnableCaching
@EnableJpaTenantDataSource
@EnableTransactionManagement
@MapperScan({"com.techstar.ai.iqs.mapper"})
public class IqsApplication implements ApplicationRunner {
    public static void main(String[] args) {
        DtkDefaultConfig.setStartMode(args);
        SpringApplication.run(IqsApplication.class, args);
    }

    @Resource
    private DatasourceFetcher datasourceFetcher;

    @Override
    public void run(ApplicationArguments args) {
        System.out.println(datasourceFetcher);
    }
}

package com.techstar.ai.iqs;

import com.techstar.ai.suggest.common.jdbc.DatasourceFetcher;
import com.techstar.itmg.dtk.dxp.context.UserContext;
import com.techstar.itmg.dtk.dxp.tenant.TenantKey;
import com.techstar.itmg.dtk.extend.comm.base.container.CommContextContainer;
import com.techstar.itmg.dtk.extend.comm.base.entity.CommContext;
import com.techstar.itmg.dtk.extend.dataauth.service.DataAuthService;
import com.techstar.itmg.dtk.extend.dataauth.service.impl.DefaultAloneDataAccessService;
import com.techstar.itmg.dtk.extend.lock.service.RedisLockUtils;
import com.techstar.itmg.dtk.runtime.annotation.start.ConditionalOnStartModel;
import com.techstar.itmg.dtk.runtime.annotation.start.EStartModel;
import com.techstar.itmg.dtk.security.manager.DefaultPermissionManager;
import com.techstar.itmg.dtk.security.manager.PermissionManager;
import com.techstar.itmg.dtk.security.manager.SystemPropertiesManager;
import com.techstar.itmg.dtk.security.properties.SystemProperties;
import com.techstar.itmg.dtk.security.service.DefaultSecuritySettingService;
import com.techstar.itmg.dtk.security.service.SecuritySettingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.Optional;

@Slf4j
@Configuration
public class WebConfiguration {

    @Bean
    public DatasourceFetcher datasourceFetcher() {
        return new DatasourceFetcher();
    }

    @Bean
    public PermissionManager permissionManager() {
        DefaultPermissionManager permissionManager = new DefaultPermissionManager();
        permissionManager.setHasPermission((userId, url) -> true);
        return permissionManager;
    }

//    @Bean
//    public SystemPropertiesManager systemPropertiesManager() {
//        return new DefaultSystemPropertiesManager();
//    }

    @Bean
    public SecuritySettingService securitySettingService(SystemPropertiesManager systemPropertiesManager) {
        SystemProperties systemProperties = new SystemProperties(true);
        Optional.ofNullable(systemProperties.getDataIntegrityTransfer()).ifPresent(x -> x.setOpen(false));
        Optional.ofNullable(systemProperties.getDataReqEncryptedTransfer()).ifPresent(x -> x.setOpen(false));
        Optional.ofNullable(systemProperties.getDataRespEncryptedTransfer()).ifPresent(x -> x.setOpen(false));
        Optional.ofNullable(systemProperties.getIpAccessControl()).ifPresent(x -> x.setOpen(false));
        Optional.ofNullable(systemProperties.getTimeAccessControl()).ifPresent(x -> x.setOpen(false));
        Optional.ofNullable(systemProperties.getDataZip()).ifPresent(x -> x.setOpen(false));
        Optional.ofNullable(systemProperties.getRateLimit()).ifPresent(x -> x.setOpen(false));
        DefaultSecuritySettingService securitySettingService = new DefaultSecuritySettingService();
        securitySettingService.setSupplier(() -> Mono.just(Map.of(TenantKey.DEFAULT_TENANT, systemProperties)));
        securitySettingService.setConsumer(c -> systemPropertiesManager.setSystemProperties(c.block()));
        securitySettingService.init();
        return securitySettingService;
    }

//    @Bean
//    public SecuritySettingService securitySettingService(SystemPropertiesManager systemPropertiesManager) {
//        SystemProperties systemProperties = new SystemProperties(true);
//        systemProperties.getDataIntegrityTransfer().setOpen(false);
//        systemProperties.getDataReqEncryptedTransfer().setOpen(false);
//        systemProperties.getDataRespEncryptedTransfer().setOpen(false);
//        systemProperties.getIpAccessControl().setOpen(false);
//        systemProperties.getTimeAccessControl().setOpen(false);
//        systemProperties.getDataZip().setOpen(false);
//        systemProperties.getRateLimit().setOpen(false);
//        DefaultSecuritySettingService securitySettingService = new DefaultSecuritySettingService();
//        securitySettingService.setSupplier(() -> Mono.just(Map.of(TenantKey.DEFAULT_TENANT, systemProperties)));
//        securitySettingService.setConsumer(c -> systemPropertiesManager.setSystemProperties(c.block()));
//        securitySettingService.init();
//        return securitySettingService;
//    }

    @Bean
    public DataAuthService dataAuthService(JdbcTemplate jdbcTemplate) {
        return new DefaultAloneDataAccessService(jdbcTemplate);
    }

    @ConditionalOnStartModel(model = {EStartModel.Cloud, EStartModel.Cluster})
    @ConditionalOnMissingBean
    @Bean
    public RedisLockUtils redisLockUtils(RedisTemplate<Object, Object> redisTemplate) {
        return new RedisLockUtils(redisTemplate);
    }

    @Bean
    public CommContextContainer commContextContainer() {
        return token -> {
            UserContext userContext = new UserContext();
            return new CommContext(token, userContext);
        };
    }

}

package org.jeecg.modules.bems.api.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * sgai-alarm Feign 专用配置。
 * <p>为该客户端的全部请求统一注入来源系统标识请求头 sys_code，sgai-alarm 按它做多租户数据隔离。</p>
 * <p>此处不加 {@code @Configuration}，避免被组件扫描后成为全局拦截器影响其他 Feign 客户端。</p>
 */
public class SgaiAlarmFeignConfig {

    /** 来源系统标识请求头名称 */
    public static final String SYS_CODE_HEADER = "sys_code";

    /** 来源系统编码默认值（照明），可通过 bqzm.sys-code 覆盖 */
    private static final String DEFAULT_SYS_CODE = "bqzm";

    @Bean
    public RequestInterceptor sgaiAlarmSysCodeInterceptor(Environment environment) {
        String sysCode = environment.getProperty("bqzm.sys-code", DEFAULT_SYS_CODE);
        return template -> template.header(SYS_CODE_HEADER, sysCode);
    }
}

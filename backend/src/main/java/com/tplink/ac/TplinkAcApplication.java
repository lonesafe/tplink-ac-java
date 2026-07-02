package com.tplink.ac;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * TP-LINK AC 服务入口。
 */
@EnableScheduling
@MapperScan("com.tplink.ac.mapper")
@SpringBootApplication
public class TplinkAcApplication {
    public static void main(String[] args) {
        // 目标TP-LINK AP只支持DTLS 1.0。必须在任何JSSE类初始化之前调整约束，
        // 否则Java 21会缓存默认禁用列表，之后再修改Security属性也不会生效。
        enableLegacyDtls10BeforeJsseInitialization();
        SpringApplication.run(TplinkAcApplication.class, args);
    }

    private static void enableLegacyDtls10BeforeJsseInitialization() {
        String key = "jdk.tls.disabledAlgorithms";
        String current = java.security.Security.getProperty(key);
        if (current == null) return;
        String updated = java.util.Arrays.stream(current.split(","))
                .map(String::trim)
                .filter(item -> !item.equalsIgnoreCase("DTLSv1.0"))
                .collect(java.util.stream.Collectors.joining(", "));
        java.security.Security.setProperty(key, updated);
    }
}

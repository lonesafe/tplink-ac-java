package com.tplink.ac.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "ac-security")
public class SecurityProperties {
    private String adminUsername, adminPassword, masterKey;

    public String getAdminUsername() {
        return adminUsername;
    }

    public void setAdminUsername(String v) {
        adminUsername = v;
    }

    public String getAdminPassword() {
        return adminPassword;
    }

    public void setAdminPassword(String v) {
        adminPassword = v;
    }

    public String getMasterKey() {
        return masterKey;
    }

    public void setMasterKey(String v) {
        masterKey = v;
    }
}

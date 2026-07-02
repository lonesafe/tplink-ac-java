package com.tplink.ac.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** CAPWAP服务参数。 */
@Configuration
@ConfigurationProperties(prefix = "ac.capwap")
public class CapwapProperties {
    private String bindAddress = "0.0.0.0";
    private int port = 5246;
    private int dataPort = 5247;
    private String publicAddress = "192.168.1.253";
    private String name = "TL-R5005PE-AC";
    private int maxAp = 50;
    private int echoTimeoutSeconds = 45;
    private int managedWlanSlotsPerRadio = 8;
    private int retransmitIntervalMillis = 3000;
    private int retransmitCount = 3;
    private String deviceUsername = "admin";
    private String devicePassword = "xxxxxx";
    private boolean allowLegacyDtls10 = true;
    private boolean dtlsVerifyRequests = true;
    private String certificate;
    private String privateKey;

    public String getBindAddress() { return bindAddress; }
    public void setBindAddress(String bindAddress) { this.bindAddress = bindAddress; }
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    public int getDataPort() { return dataPort; }
    public void setDataPort(int dataPort) { this.dataPort = dataPort; }
    public String getPublicAddress() { return publicAddress; }
    public void setPublicAddress(String publicAddress) { this.publicAddress = publicAddress; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getMaxAp() { return maxAp; }
    public void setMaxAp(int maxAp) { this.maxAp = maxAp; }
    public int getEchoTimeoutSeconds() { return echoTimeoutSeconds; }
    public void setEchoTimeoutSeconds(int echoTimeoutSeconds) { this.echoTimeoutSeconds = echoTimeoutSeconds; }
    public int getManagedWlanSlotsPerRadio() { return managedWlanSlotsPerRadio; }
    public void setManagedWlanSlotsPerRadio(int managedWlanSlotsPerRadio) { this.managedWlanSlotsPerRadio = managedWlanSlotsPerRadio; }
    public int getRetransmitIntervalMillis() { return retransmitIntervalMillis; }
    public void setRetransmitIntervalMillis(int value) { this.retransmitIntervalMillis = value; }
    public int getRetransmitCount() { return retransmitCount; }
    public void setRetransmitCount(int retransmitCount) { this.retransmitCount = retransmitCount; }
    public String getDeviceUsername() { return deviceUsername; }
    public void setDeviceUsername(String deviceUsername) { this.deviceUsername = deviceUsername; }
    public String getDevicePassword() { return devicePassword; }
    public void setDevicePassword(String devicePassword) { this.devicePassword = devicePassword; }
    public boolean isAllowLegacyDtls10() { return allowLegacyDtls10; }
    public void setAllowLegacyDtls10(boolean allowLegacyDtls10) { this.allowLegacyDtls10 = allowLegacyDtls10; }
    public boolean isDtlsVerifyRequests() { return dtlsVerifyRequests; }
    public void setDtlsVerifyRequests(boolean dtlsVerifyRequests) { this.dtlsVerifyRequests = dtlsVerifyRequests; }
    public String getCertificate() { return certificate; }
    public void setCertificate(String certificate) { this.certificate = certificate; }
    public String getPrivateKey() { return privateKey; }
    public void setPrivateKey(String privateKey) { this.privateKey = privateKey; }
}

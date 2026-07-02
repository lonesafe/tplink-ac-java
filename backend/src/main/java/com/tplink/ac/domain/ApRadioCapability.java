package com.tplink.ac.domain;

/** AP通过Join Request协商得到的单张Radio能力。 */
public class ApRadioCapability {
    private String apMac;
    private String model;
    private Long modelId;
    private String hardwareVersion;
    private Integer radioId;
    private String frequency;
    private Integer maxSsid;
    private Integer maxClients;
    private Integer maxTxPower;
    private Integer minTxPower;
    private Integer defaultTxPower;
    private Integer defaultBandwidth;
    private String allowedChannels;
    private Boolean support11ac;
    private Integer externalRadioCount;
    private Boolean hdAp;
    private Boolean trunkSupported;
    private String rawHex;

    public String getApMac() { return apMac; } public void setApMac(String v) { apMac=v; }
    public String getModel() { return model; } public void setModel(String v) { model=v; }
    public Long getModelId() { return modelId; } public void setModelId(Long v) { modelId=v; }
    public String getHardwareVersion() { return hardwareVersion; } public void setHardwareVersion(String v) { hardwareVersion=v; }
    public Integer getRadioId() { return radioId; } public void setRadioId(Integer v) { radioId=v; }
    public String getFrequency() { return frequency; } public void setFrequency(String v) { frequency=v; }
    public Integer getMaxSsid() { return maxSsid; } public void setMaxSsid(Integer v) { maxSsid=v; }
    public Integer getMaxClients() { return maxClients; } public void setMaxClients(Integer v) { maxClients=v; }
    public Integer getMaxTxPower() { return maxTxPower; } public void setMaxTxPower(Integer v) { maxTxPower=v; }
    public Integer getMinTxPower() { return minTxPower; } public void setMinTxPower(Integer v) { minTxPower=v; }
    public Integer getDefaultTxPower() { return defaultTxPower; } public void setDefaultTxPower(Integer v) { defaultTxPower=v; }
    public Integer getDefaultBandwidth() { return defaultBandwidth; } public void setDefaultBandwidth(Integer v) { defaultBandwidth=v; }
    public String getAllowedChannels() { return allowedChannels; } public void setAllowedChannels(String v) { allowedChannels=v; }
    public Boolean getSupport11ac() { return support11ac; } public void setSupport11ac(Boolean v) { support11ac=v; }
    public Integer getExternalRadioCount() { return externalRadioCount; } public void setExternalRadioCount(Integer v) { externalRadioCount=v; }
    public Boolean getHdAp() { return hdAp; } public void setHdAp(Boolean v) { hdAp=v; }
    public Boolean getTrunkSupported() { return trunkSupported; } public void setTrunkSupported(Boolean v) { trunkSupported=v; }
    public String getRawHex() { return rawHex; } public void setRawHex(String v) { rawHex=v; }
}

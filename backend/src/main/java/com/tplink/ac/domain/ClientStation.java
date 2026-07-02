package com.tplink.ac.domain;

import java.time.LocalDateTime;

/** 无线客户端的当前在线状态。 */
public class ClientStation {
    private String mac;
    private String apMac;
    private Integer radioId;
    private Integer wlanId;
    private Integer rssi;
    private String ip;
    private LocalDateTime lastSeen;

    public String getMac() { return mac; }
    public void setMac(String mac) { this.mac = mac; }
    public String getApMac() { return apMac; }
    public void setApMac(String apMac) { this.apMac = apMac; }
    public Integer getRadioId() { return radioId; }
    public void setRadioId(Integer radioId) { this.radioId = radioId; }
    public Integer getWlanId() { return wlanId; }
    public void setWlanId(Integer wlanId) { this.wlanId = wlanId; }
    public Integer getRssi() { return rssi; }
    public void setRssi(Integer rssi) { this.rssi = rssi; }
    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }
    public LocalDateTime getLastSeen() { return lastSeen; }
    public void setLastSeen(LocalDateTime lastSeen) { this.lastSeen = lastSeen; }
}

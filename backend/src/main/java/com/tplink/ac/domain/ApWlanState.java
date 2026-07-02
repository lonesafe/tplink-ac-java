package com.tplink.ac.domain;
public class ApWlanState {
    private String apMac; private Integer radioId; private Integer wlanId; private Long networkId; private Long networkVersion;
    public String getApMac(){return apMac;} public void setApMac(String v){apMac=v;}
    public Integer getRadioId(){return radioId;} public void setRadioId(Integer v){radioId=v;}
    public Integer getWlanId(){return wlanId;} public void setWlanId(Integer v){wlanId=v;}
    public Long getNetworkId(){return networkId;} public void setNetworkId(Long v){networkId=v;}
    public Long getNetworkVersion(){return networkVersion;} public void setNetworkVersion(Long v){networkVersion=v;}
}

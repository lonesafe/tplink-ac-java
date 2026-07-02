package com.tplink.ac.dto;
import com.tplink.ac.domain.WirelessNetwork;
public record WirelessNetworkView(Long id,String name,String ssid,Integer vlanId,Integer radioMask,Boolean enabled,Boolean hidden,String securityMode,Long version,boolean passwordSet){public static WirelessNetworkView of(WirelessNetwork n){return new WirelessNetworkView(n.getId(),n.getName(),n.getSsid(),n.getVlanId(),n.getRadioMask(),n.getEnabled(),n.getHidden(),n.getSecurityMode(),n.getVersion(),n.getPassword()!=null&&!n.getPassword().isEmpty());}}

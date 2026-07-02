package com.tplink.ac.service;

import com.tplink.ac.domain.WirelessNetwork;
import com.tplink.ac.mapper.WirelessNetworkMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 无线服务CRUD。
 */
@Service
public class WirelessNetworkService {
    private final WirelessNetworkMapper mapper;
    private final com.tplink.ac.security.SecretCodec secrets;

    public WirelessNetworkService(WirelessNetworkMapper mapper, com.tplink.ac.security.SecretCodec secrets) {
        this.mapper = mapper;
        this.secrets = secrets;
    }

    public List<WirelessNetwork> findAll() {
        var list = mapper.findAll();
        list.forEach(this::decrypt);
        return list;
    }

    public WirelessNetwork findById(Long id) {
        return decrypt(mapper.findById(id));
    }

    @Transactional
    public WirelessNetwork save(WirelessNetwork network) {
        if (network.getId() != null && (network.getPassword() == null || network.getPassword().isBlank()))
            network.setPassword(findById(network.getId()).getPassword());
        validate(network);
        if ("OPEN".equals(network.getSecurityMode())) network.setPassword(null);
        network.setPassword(secrets.encrypt(network.getPassword()));
        if (network.getId() == null) mapper.insert(network);
        else mapper.update(network);
        return mapper.findById(network.getId());
    }

    @Transactional
    public void delete(Long id) {
        mapper.delete(id);
    }

    private void validate(WirelessNetwork network) {
        if (network.getSsid() == null || network.getSsid().isBlank())
            throw new IllegalArgumentException("SSID不能为空");
        if (network.getSsid().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 32)
            throw new IllegalArgumentException("SSID不能超过32字节");
        if (network.getName() == null || network.getName().isBlank())
            throw new IllegalArgumentException("无线名称不能为空");
        if (network.getVlanId() == null || network.getVlanId() < 1 || network.getVlanId() > 4094)
            throw new IllegalArgumentException("VLAN必须在1到4094之间");
        if (network.getRadioMask() == null || (network.getRadioMask() & ~0x03) != 0 || network.getRadioMask() == 0)
            throw new IllegalArgumentException("Radio掩码只允许1、2、3");
        if (network.getSecurityMode() == null || (!"WPA2_PSK".equals(network.getSecurityMode())
                && !"OPEN".equals(network.getSecurityMode())))
            throw new IllegalArgumentException("仅支持OPEN和WPA2_PSK");
        if ("WPA2_PSK".equals(network.getSecurityMode())
                && (network.getPassword() == null || network.getPassword().length() < 8))
            throw new IllegalArgumentException("WPA2密码至少8个字符");
    }

    private WirelessNetwork decrypt(WirelessNetwork n) {
        if (n != null) n.setPassword(secrets.decrypt(n.getPassword()));
        return n;
    }

    @jakarta.annotation.PostConstruct
    @Transactional
    public void migratePlaintextPasswords() {
        for (var n : mapper.findAll())
            if (n.getPassword() != null && !n.getPassword().startsWith("enc:v1:")) {
                n.setPassword(secrets.encrypt(n.getPassword()));
                mapper.update(n);
            }
    }
}

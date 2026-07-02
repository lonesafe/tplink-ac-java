package com.tplink.ac.service;

import com.tplink.ac.domain.WirelessNetwork;
import com.tplink.ac.mapper.WirelessNetworkMapper;
import com.tplink.ac.security.SecretCodec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 无线配置校验和密码处理回归测试。 */
class WirelessNetworkServiceTest {
    @Test
    void openNetworkShouldBeSavedWithoutPasswordPayload() {
        WirelessNetworkMapper mapper = mock(WirelessNetworkMapper.class);
        SecretCodec codec = mock(SecretCodec.class);
        when(codec.encrypt(null)).thenReturn(null);
        when(mapper.findById(1L)).thenAnswer(invocation -> invocation.getArgument(0) == null ? null : network());

        WirelessNetworkService service = new WirelessNetworkService(mapper, codec);
        WirelessNetwork network = network();
        network.setSecurityMode("OPEN");
        network.setPassword("should-be-cleared");

        service.save(network);

        verify(codec).encrypt(null);
        verify(mapper).update(any(WirelessNetwork.class));
    }

    @Test
    void invalidRadioMaskShouldBeRejected() {
        WirelessNetworkMapper mapper = mock(WirelessNetworkMapper.class);
        SecretCodec codec = mock(SecretCodec.class);
        WirelessNetworkService service = new WirelessNetworkService(mapper, codec);
        WirelessNetwork network = network();
        network.setRadioMask(4);

        assertThatThrownBy(() -> service.save(network))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Radio掩码");
        verifyNoInteractions(codec, mapper);
    }

    @Test
    void unsupportedSecurityModeShouldBeRejected() {
        WirelessNetworkMapper mapper = mock(WirelessNetworkMapper.class);
        SecretCodec codec = mock(SecretCodec.class);
        WirelessNetworkService service = new WirelessNetworkService(mapper, codec);
        WirelessNetwork network = network();
        network.setSecurityMode("WPA3_SAE");

        assertThatThrownBy(() -> service.save(network))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("仅支持OPEN和WPA2_PSK");
        verifyNoInteractions(codec, mapper);
    }

    private WirelessNetwork network() {
        WirelessNetwork network = new WirelessNetwork();
        network.setId(1L);
        network.setName("office");
        network.setSsid("office-5g");
        network.setPassword("12345678");
        network.setVlanId(100);
        network.setRadioMask(3);
        network.setEnabled(true);
        network.setHidden(false);
        network.setSecurityMode("WPA2_PSK");
        return network;
    }
}

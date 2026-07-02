package com.tplink.ac.service;

import org.junit.jupiter.api.Test;
import java.util.HexFormat;
import static org.assertj.core.api.Assertions.assertThat;

/** 使用现场XAP1807 Join Request中的private 0x51验证能力协商解析。 */
class ApCapabilityServiceTest {
    @Test
    void shouldParseXap1807RadioCapabilities() {
        byte[] value = HexFormat.of().parseHex(
                "010001004edcbbe300000000000000060113544c2d5841503138303747432d506f452f4443"
                + "08010109204231383037414139393031384132394531354139423032323536453839323333"
                + "0a0e4345494c494e474d4f554e544150"
                + "071e0007000001020008020200800302001804020003050200180a0101120101"
                + "07210008000001020008020200800302001804020003050200180601010a0101120101");
        var service = new ApCapabilityService(null, null);
        var radios = service.parse("f4:2a:7d:8e:ef:52", value);

        assertThat(radios).hasSize(2);
        assertThat(radios.get(0).getModel()).isEqualTo("TL-XAP1807GC-PoE/DC");
        assertThat(radios.get(0).getModelId()).isEqualTo(0x4edcbbe3L);
        assertThat(radios).extracting(r -> r.getFrequency()).containsExactly("2.4G", "5G");
        assertThat(radios).extracting(r -> r.getMaxClients()).containsExactly(128, 128);
        assertThat(radios).extracting(r -> r.getMaxTxPower()).containsExactly(24, 24);
        assertThat(radios).extracting(r -> r.getMinTxPower()).containsExactly(3, 3);
    }
}

package com.tplink.ac.capwap;

import com.tplink.ac.capwap.codec.Bytes;
import com.tplink.ac.capwap.codec.CapwapCodec;
import com.tplink.ac.capwap.codec.TplinkVendorCodec;
import com.tplink.ac.capwap.codec.CapwapPacketFactory;
import com.tplink.ac.config.CapwapProperties;
import com.tplink.ac.capwap.model.CapwapMessageType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** CAPWAP字节协议回归测试。 */
class CapwapCodecTest {
    @Test
    void shouldRoundTripControlMessage() {
        byte[] encoded = CapwapCodec.encode(0, 1, CapwapMessageType.DISCOVERY_RESPONSE, 7,
                List.of(CapwapCodec.tlv(4, Bytes.text("tplink-ac")),
                        TplinkVendorCodec.encode(0x86, new byte[]{3, 0, 60, 0})));
        var decoded = CapwapCodec.decode(encoded);
        assertThat(decoded.messageType()).isEqualTo(CapwapMessageType.DISCOVERY_RESPONSE);
        assertThat(decoded.sequence()).isEqualTo(7);
        assertThat(decoded.radioId()).isEqualTo(1);
        assertThat(decoded.elements()).hasSize(2);
        var vendor = TplinkVendorCodec.decode(decoded.elements().get(1));
        assertThat(vendor.vendorId()).isEqualTo(0x12345678L);
        assertThat(vendor.type()).isEqualTo(0x86);
        assertThat(vendor.value()).containsExactly(3, 0, 60, 0);
    }

    @Test
    void shouldDecodeCapturedDiscoveryHeader() {
        byte[] packet = java.util.HexFormat.of().parseHex(
                "001043000000000000000001010008000014000102");
        var decoded = CapwapCodec.decode(packet);
        assertThat(decoded.messageType()).isEqualTo(1);
        assertThat(decoded.elements().get(0).type()).isEqualTo(20);
        assertThat(decoded.elements().get(0).value()).containsExactly(2);
    }

    @Test
    void shouldBuildValidDiscoveryResponse() {
        CapwapProperties properties = new CapwapProperties();
        CapwapPacketFactory factory = new CapwapPacketFactory(properties);
        byte[] requestBytes = java.util.HexFormat.of().parseHex(
                "001043000000000000000001010008000014000102");
        var response = CapwapCodec.decode(factory.discoveryResponse(CapwapCodec.decode(requestBytes), 2));
        assertThat(response.messageType()).isEqualTo(CapwapMessageType.DISCOVERY_RESPONSE);
        assertThat(response.elements()).extracting(e -> e.type()).contains(1, 4, 5, 10, 1048);
    }
}

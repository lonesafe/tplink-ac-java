package com.tplink.ac.capwap;

import com.tplink.ac.capwap.codec.CapwapCodec;
import com.tplink.ac.capwap.codec.CapwapPacketFactory;
import com.tplink.ac.capwap.codec.TplinkVendorCodec;
import com.tplink.ac.config.CapwapProperties;
import com.tplink.ac.domain.WirelessNetwork;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证根据原生抓包还原的WLAN配置布局。 */
class CapwapPacketFactoryTest {
    private final CapwapPacketFactory factory = new CapwapPacketFactory(new CapwapProperties());

    @Test
    void shouldEncodeCapturedWlanAndPasswordLayout() {
        WirelessNetwork network = network("lonesafe_5G", "shuijing", "WPA2_PSK");
        var message = CapwapCodec.decode(factory.wlanConfiguration(0x18, 1, 1, network));
        assertThat(message.messageType()).isEqualTo(0x0033dd01);
        assertThat(message.sequence()).isEqualTo(0x18);
        assertThat(message.elements().get(0).value()[16]).isZero(); // MAC Mode
        assertThat(message.elements().get(0).value()[17]).isEqualTo((byte) 1); // Tunnel Mode
        assertThat(message.elements().get(0).value()[18]).isEqualTo((byte) 1); // 广播SSID
        assertThat(new String(message.elements().get(0).value(), StandardCharsets.ISO_8859_1))
                .contains("lonesafe_5G");
        var security = TplinkVendorCodec.decode(message.elements().get(1));
        assertThat(security.vendorId()).isEqualTo(0x12345678L);
        assertThat(security.vendorElementId()).isEqualTo(0x63);
        assertThat(security.type()).isEqualTo(0x63);
        assertThat(new String(security.value(), StandardCharsets.ISO_8859_1)).endsWith("shuijing");
    }

    @Test
    void openNetworkMustNotContainPassword() {
        var message = CapwapCodec.decode(factory.wlanConfiguration(1, 1, 1,
                network("guest", null, "OPEN")));
        var security = TplinkVendorCodec.decode(message.elements().get(1));
        assertThat(security.value()[security.value().length - 1]).isZero();
    }

    @Test
    void shouldEncodeRadioOneExactlyAsNativeAcCapture() {
        var message = CapwapCodec.decode(factory.radioConfiguration(0x11, 1));

        assertThat(message.messageType()).isEqualTo(7);
        assertThat(message.sequence()).isEqualTo(0x11);
        assertThat(message.radioId()).isEqualTo(1);
        assertThat(message.elements()).extracting(element -> element.type())
                .containsExactly(31, 1028, 1030, 1041, 1046, 37, 37, 37, 37);
        assertThat(message.elements().get(0).value()).containsExactly(1, 1);
        assertThat(message.elements().get(1).value())
                .containsExactly(HexFormat.of().parseHex("0100010200000000"));

        var advanced = TplinkVendorCodec.decode(message.elements().get(5));
        assertThat(advanced.vendorId()).isZero();
        assertThat(advanced.vendorElementId()).isZero();
        assertThat(advanced.type()).isEqualTo(0x08);
        assertThat(advanced.value()).containsExactly(HexFormat.of().parseHex(
                "010a0201008000010100000000000a0000000000000000000000"));
    }

    @Test
    void shouldEncodeRadioTwoExactlyAsNativeAcCapture() {
        var message = CapwapCodec.decode(factory.radioConfiguration(0x13, 2));

        assertThat(message.messageType()).isEqualTo(7);
        assertThat(message.sequence()).isEqualTo(0x13);
        assertThat(message.radioId()).isEqualTo(1);
        assertThat(message.elements()).extracting(element -> element.type())
                .containsExactly(31, 1028, 1030, 1041, 1046, 37, 37, 37, 37, 37);
        assertThat(message.elements().get(0).value()).containsExactly(2, 1);
        assertThat(message.elements().get(3).value())
                .containsExactly(HexFormat.of().parseHex("02000017"));

        var acRates = TplinkVendorCodec.decode(message.elements().get(7));
        assertThat(acRates.type()).isEqualTo(0x2B);
        assertThat(acRates.value()).containsExactly(2, 0, 0x0B, 0);
        var specialRates = TplinkVendorCodec.decode(message.elements().get(9));
        assertThat(specialRates.type()).isEqualTo(0x8E);
        assertThat(specialRates.value()).containsExactly(2, 0, 1, 0, 0, 0, 0, 0x0C);
    }

    @Test
    void shouldRejectRadioWithoutCapturedTemplate() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> factory.radioConfiguration(1, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Radio ID 1和2");
    }

    @Test
    void shouldEncodeNativeRadioDisableAndWlanPostConfiguration() {
        var disable = CapwapCodec.decode(factory.radioAdministrativeState(0x10, 1, false));
        assertThat(disable.radioId()).isEqualTo(1);
        assertThat(disable.elements().get(0).value()).containsExactly(1, 2);

        var bandwidth = CapwapCodec.decode(factory.wlanBandwidthControl(0x19, 2, 1));
        var bandwidthPrivate = TplinkVendorCodec.decode(bandwidth.elements().get(0));
        assertThat(bandwidthPrivate.type()).isEqualTo(0x45);
        assertThat(bandwidthPrivate.value())
                .containsExactly(HexFormat.of().parseHex("0100000000000000000201"));

        var extension = CapwapCodec.decode(factory.wlanConfigurationExtension(0x1a, 2, 1));
        var extensionPrivate = TplinkVendorCodec.decode(extension.elements().get(0));
        assertThat(extensionPrivate.type()).isEqualTo(0xC0);
        assertThat(extensionPrivate.value())
                .containsExactly(HexFormat.of().parseHex("02000000080100000003020100"));
    }

    @Test
    void shouldEncodeFactoryNativePreludeAsIndependentRequests() {
        AtomicInteger sequence = new AtomicInteger(2);
        var commands = factory.nativePreRadioConfiguration(sequence::getAndIncrement);

        assertThat(commands).hasSize(14);
        var first = CapwapCodec.decode(commands.get(0));
        assertThat(first.radioId()).isEqualTo(1);
        assertThat(first.sequence()).isEqualTo(2);
        var private50 = TplinkVendorCodec.decode(first.elements().get(0));
        assertThat(private50.vendorId()).isZero();
        assertThat(private50.vendorElementId()).isZero();
        assertThat(private50.type()).isEqualTo(0x50);
        assertThat(private50.value()).containsExactly(
                HexFormat.of().parseHex("000000010000000000010000"));

        var compound = CapwapCodec.decode(commands.get(7));
        assertThat(compound.elements()).extracting(element -> element.type())
                .containsExactly(37, 37, 12, 23, 37, 37, 37);
    }

    @Test
    void shouldEncodeFactoryNativeTimePrefix() {
        var message = CapwapCodec.decode(factory.nativeTimeSync(0x16));
        var time = TplinkVendorCodec.decode(message.elements().get(0));
        assertThat(message.radioId()).isEqualTo(1);
        assertThat(time.vendorId()).isZero();
        assertThat(time.type()).isEqualTo(0x83);
        assertThat(HexFormat.of().formatHex(time.value(), 0, 4)).isEqualTo("0000001a");
        int jsonLength = java.nio.ByteBuffer.wrap(time.value(), 4, 4).getInt();
        assertThat(time.value()[8]).isZero();
        assertThat(jsonLength).isEqualTo(time.value().length - 9);
        assertThat(new String(time.value(), 9, jsonLength, StandardCharsets.UTF_8))
                .contains("\\/").startsWith("{\"method\":\"do\"");
    }

    private WirelessNetwork network(String ssid, String password, String mode) {
        WirelessNetwork network = new WirelessNetwork();
        network.setSsid(ssid); network.setPassword(password); network.setSecurityMode(mode);
        network.setVlanId(100); network.setHidden(false);
        return network;
    }
}

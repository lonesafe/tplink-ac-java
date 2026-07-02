package com.tplink.ac.capwap.codec;

import com.tplink.ac.capwap.model.CapwapMessage;
import com.tplink.ac.capwap.model.CapwapMessageType;
import com.tplink.ac.capwap.model.CapwapTlv;
import com.tplink.ac.config.CapwapProperties;
import com.tplink.ac.domain.WirelessNetwork;
import com.tplink.ac.domain.ApRadioCapability;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** 按实机报文组织AC响应和配置更新。 */
@Component
public class CapwapPacketFactory {
    private final CapwapProperties properties;

    public CapwapPacketFactory(CapwapProperties properties) { this.properties = properties; }

    public byte[] discoveryResponse(CapwapMessage request, int activeApCount) {
        List<CapwapTlv> tlvs = new ArrayList<>();
        tlvs.add(CapwapCodec.tlv(4, Bytes.text(properties.getName())));

        byte[] software = Bytes.text("1.0.0 tplink-ac");
        byte[] hardware = Bytes.text("tplink-ac Java");
        ByteBuffer descriptor = ByteBuffer.allocate(28 + software.length + hardware.length);
        descriptor.putShort((short) 0).putShort((short) 256);
        descriptor.putShort((short) activeApCount).putShort((short) properties.getMaxAp());
        descriptor.put((byte) 2).put((byte) 1).put((byte) 4).put((byte) 0);
        descriptor.putInt((int) TplinkVendorCodec.TPLINK_VENDOR_ID).putShort((short) 5)
                .putShort((short) software.length).put(software);
        descriptor.putInt((int) TplinkVendorCodec.TPLINK_VENDOR_ID).putShort((short) 4)
                .putShort((short) hardware.length).put(hardware);
        tlvs.add(CapwapCodec.tlv(1, descriptor.array()));
        tlvs.add(CapwapCodec.tlv(1048, new byte[]{1, 0, 0, 0, 0x2f}));
        tlvs.add(CapwapCodec.tlv(1048, new byte[]{2, 0, 0, 0, 0x3f}));
        tlvs.add(CapwapCodec.tlv(10, Bytes.concat(Bytes.ipv4(properties.getPublicAddress()), Bytes.u16(activeApCount))));
        tlvs.add(CapwapCodec.tlv(5, Bytes.concat(new byte[]{0}, Bytes.text(properties.getName()), new byte[]{0})));
        return CapwapCodec.encode(0, Math.max(1, request.radioId()), CapwapMessageType.DISCOVERY_RESPONSE,
                request.sequence(), tlvs);
    }

    public byte[] joinResponse(CapwapMessage request, byte[] sessionId) {
        List<CapwapTlv> tlvs = new ArrayList<>();
        tlvs.add(resultCode(0));
        tlvs.add(CapwapCodec.tlv(4, Bytes.text(properties.getName())));
        /*
         * 原厂Join Response中的AC Descriptor。AP会在Join阶段保存AC能力，后续完整
         * Radio配置是否被接受与这里宣告的硬件/软件能力有关，不能只返回AC名称。
         */
        tlvs.add(CapwapCodec.tlv(1, hex(
                "000c01000002003202010004123456780005001c312e312e31204275696c64203234313130382052656c2e3630383535"
                        + "1234567800040012544c2d523530303550452d41432076312e30")));
        tlvs.add(CapwapCodec.tlv(53, new byte[]{1}));
        tlvs.add(CapwapCodec.tlv(30, Bytes.ipv4(properties.getPublicAddress())));
        tlvs.add(CapwapCodec.tlv(10, Bytes.concat(Bytes.ipv4(properties.getPublicAddress()), Bytes.u16(2))));
        tlvs.add(CapwapCodec.tlv(1048, new byte[]{1, 0, 0, 0, 0x2f}));
        tlvs.add(CapwapCodec.tlv(1048, new byte[]{2, 0, 0, 0, 0x3f}));
        tlvs.add(CapwapCodec.tlv(50, sessionId));
        tlvs.add(TplinkVendorCodec.encode(0, 0, 0x8f,
                hex("0002005f000102002c00017f")));
        tlvs.add(TplinkVendorCodec.encode(0x1d, Bytes.u32(2))); // 本地转发模式
        tlvs.add(CapwapCodec.tlv(5, Bytes.concat(new byte[]{0}, Bytes.text(properties.getName()), new byte[]{0})));
        return CapwapCodec.encode(0, request.radioId(), CapwapMessageType.JOIN_RESPONSE, request.sequence(), tlvs);
    }

    public byte[] configurationStatusResponse(CapwapMessage request, String username, String password) {
        List<CapwapTlv> tlvs = new ArrayList<>();
        tlvs.add(CapwapCodec.tlv(16, new byte[]{1, 0, 120}));
        tlvs.add(CapwapCodec.tlv(40, new byte[]{1}));
        tlvs.add(CapwapCodec.tlv(2, Bytes.ipv4(properties.getPublicAddress())));
        tlvs.add(TplinkVendorCodec.encode(0, 0, 0x76, hex(
                "0004001b00080000003f00000019000f0008000677714d76454f000a00823062653762623634313435636163363938313539306536633339353863626430"
                        + "003e3261663938333066323232653263333665393064396637643130383833363735363432623438643966383964316136613865646534353366383432323066"
                        + "00203633393465646135393932323062353463626461633230626632613031646234001d0021206433366231343033623637323430326532373139653337376163316130643836")));
        // 设备账户使用两个64字节定长字段。
        ByteBuffer account = ByteBuffer.allocate(128);
        putFixed(account, username, 64);
        putFixed(account, password, 64);
        tlvs.add(TplinkVendorCodec.encode(0, 0, 0x3d, account.array()));
        tlvs.add(CapwapCodec.tlv(12, hex("141e")));
        tlvs.add(TplinkVendorCodec.encode(0, 0, 0x26, hex("0000006f0000002e")));
        return CapwapCodec.encode(0, request.radioId(), CapwapMessageType.CONFIG_STATUS_RESPONSE,
                request.sequence(), tlvs);
    }

    public byte[] simpleResponse(CapwapMessage request, int responseType) {
        List<CapwapTlv> elements;
        if (responseType == CapwapMessageType.CHANGE_STATE_RESPONSE
                || responseType == CapwapMessageType.ECHO_RESPONSE) {
            elements = List.of();
        } else if (responseType == CapwapMessageType.WTP_EVENT_RESPONSE) {
            // 原厂对WTP Event返回private 0x85=00，再返回成功Result Code。
            elements = List.of(TplinkVendorCodec.encode(0, 0, 0x85, new byte[]{0}), resultCode(0));
        } else {
            elements = List.of(resultCode(0));
        }
        return CapwapCodec.encode(0, request.radioId(), responseType, request.sequence(), elements);
    }

    public byte[] configurationUpdate(int sequence, CapwapTlv... elements) {
        return CapwapCodec.encode(0, 0, CapwapMessageType.CONFIG_UPDATE_REQUEST, sequence, List.of(elements));
    }

    /** 原厂AC进入RUN态后的第1条配置：AC IPv4地址和16字节保留字段。 */
    public byte[] nativeControllerIdentity(int sequence) {
        return nativeConfigurationUpdate(sequence,
                CapwapCodec.tlv(30, Bytes.ipv4(properties.getPublicAddress())),
                CapwapCodec.tlv(54, new byte[16]));
    }

    /**
     * 原厂AC在Radio配置前逐条发送的私有初始化命令。
     * 每个数组项对应一条独立的Configuration Update Request，不能合并。
     */
    public List<byte[]> nativePreRadioConfiguration(java.util.function.IntSupplier sequence) {
        List<byte[]> commands = new ArrayList<>();
        commands.add(nativePrivate(sequence.getAsInt(), 0x50, "000000010000000000010000"));
        for (String value : List.of(
                "0001000b00020000", "0001001500020001", "0001000e00020101",
                "00010017000102", "00010018000102", "0001001a000101")) {
            commands.add(nativePrivate(sequence.getAsInt(), 0x76, value));
        }
        commands.add(nativeConfigurationUpdate(sequence.getAsInt(),
                TplinkVendorCodec.encode(0, 0, 0x05, hex("0000012c00000006")),
                TplinkVendorCodec.encode(0, 0, 0x3c,
                        hex("000000010000012c00000000000000000000000000000000")),
                CapwapCodec.tlv(12, hex("141e")),
                CapwapCodec.tlv(23, hex("00000e10")),
                TplinkVendorCodec.encode(0, 0, 0x30, hex("00000000")),
                TplinkVendorCodec.encode(0, 0, 0x6f, hex("00000001")),
                TplinkVendorCodec.encode(0, 0, 0xad, hex("00"))));
        commands.add(nativePrivate(sequence.getAsInt(), 0x9f, "000017"));
        commands.add(nativePrivate(sequence.getAsInt(), 0x3a, "0114040a"));
        commands.add(nativePrivate(sequence.getAsInt(), 0x55, "010001007800780078"));
        for (String value : List.of(
                "00180000000900001f9000000000000000000000000000000000",
                "00180000001300001f9000000000000000000000000000000000",
                "00180000000800001f9000000000000000000000000000000000")) {
            commands.add(nativePrivate(sequence.getAsInt(), 0x2a, value));
        }
        return commands;
    }

    /** 原厂AC在两张Radio完成配置后、创建第一个WLAN前发送的固定前置链。 */
    public List<byte[]> nativePreWlanConfiguration(java.util.function.IntSupplier sequence) {
        List<byte[]> commands = new ArrayList<>();
        commands.add(nativePrivate(sequence.getAsInt(), 0x9d, "01003c"));
        commands.add(nativePrivate(sequence.getAsInt(), 0x57,
                "01010001bf00b014000a01bf00ab14000a01080202000000000000000000000000000000"));
        commands.add(nativeTimeSync(sequence.getAsInt()));
        commands.add(nativePrivate(sequence.getAsInt(), 0x2a,
                "004400000000000000000000000100000000000000000000000000000001ac1794bff0c0000000000fff00000000000000000000000000000000000000000000000000000000"));
        return commands;
    }

    /** 原厂AC创建全部WLAN后连续发送两次的提交/收敛命令。 */
    public List<byte[]> nativePostWlanConfiguration(java.util.function.IntSupplier sequence) {
        String value = "000000020000001000000000000000000000000000000000";
        return List.of(nativePrivate(sequence.getAsInt(), 0x66, value),
                nativePrivate(sequence.getAsInt(), 0x66, value));
    }

    /** 下发管理账户，字段布局与抓包中的private 0x3d一致。 */
    public byte[] accountUpdate(int sequence, String username, String password) {
        ByteBuffer account = ByteBuffer.allocate(128);
        putFixed(account, username, 64);
        putFixed(account, password, 64);
        return configurationUpdate(sequence, TplinkVendorCodec.encode(0, 0, 0x3d, account.array()));
    }

    /**
     * 创建 WLAN 并下发原生 AC 已确认的安全参数。
     *
     * 目前只发送两类已经在原生抓包/协议整理文档里明确确认过的内容：
     * 1. IEEE 802.11 Add WLAN（元素 1024）
     * 2. TP-LINK private 0x63（无线服务安全参数）
     *
     * 注意：
     * 旧实现额外拼接了 private 0x54“无线服务启用参数”。
     * 这个元素并不是当前文档中已经确认的原生 WLAN 创建路径，而且现场现象是：
     * - AP 会 ACK WLAN 配置；
     * - AP 自报 WLAN 列表里也能看到 SSID；
     * - 但空口就是不广播。
     *
     * 这更像是“配置被写进去了，但服务启用态被错误覆盖/错误绑定”，
     * 因此先回到更接近原生 AC 的最小集合：AddWlan + 0x63。
     * 若后续抓包再次确认 0x54 的精确结构，再按原生格式补回。
     */
    public byte[] wlanConfiguration(int sequence, int radioId, int wlanId, WirelessNetwork network) {
        byte[] ssid = network.getSsid().getBytes(StandardCharsets.UTF_8);
        ByteBuffer addWlan = ByteBuffer.allocate(19 + ssid.length);
        addWlan.put((byte) radioId).put((byte) wlanId).putShort((short) 0x8000);
        addWlan.put((byte) 0).put((byte) 0).putShort((short) 0); // 无动态WEP密钥
        addWlan.put(new byte[6]);                               // Group TSC
        /*
         * 真实AC抓包的五个尾字段依次为：QoS=0、AuthType=0、MACMode=0、
         * TunnelMode=1、SSID广播标志=1。旧代码错误地写成0/0/1/1/0，导致AP虽然
         * ACK并保存SSID，但VAP的MAC模式及广播开关与原生值相反。
         * TP-LINK在该字段使用1表示广播、0表示隐藏。
         */
        addWlan.put((byte) 0).put((byte) 0).put((byte) 0).put((byte) 1)
                .put((byte) (Boolean.TRUE.equals(network.getHidden()) ? 0 : 1));
        addWlan.put(ssid);

        boolean open = "OPEN".equalsIgnoreCase(network.getSecurityMode());
        byte[] password = open || network.getPassword() == null ? new byte[0]
                : network.getPassword().getBytes(StandardCharsets.UTF_8);
        ByteBuffer security = ByteBuffer.allocate(17 + password.length);
        security.put((byte) radioId).put((byte) wlanId);
        security.putInt(network.getVlanId());
        security.put((byte) (open ? 0 : 3)).putShort((short) (open ? 0 : 1)).put((byte) (open ? 0 : 3));
        security.putInt(open ? 0 : 0x151).putShort((short) (open ? 0 : 0x8000));
        security.put((byte) password.length).put(password);

        List<CapwapTlv> tlvs = List.of(
                CapwapCodec.tlv(1024, addWlan.array()),
                TplinkVendorCodec.encode(TplinkVendorCodec.TPLINK_VENDOR_ID, 0x63, 0x63, security.array()));
        return CapwapCodec.encode(0, radioId, CapwapMessageType.WLAN_CONFIG_REQUEST, sequence, tlvs);
    }

    /** RFC 5416 IEEE 802.11 Delete WLAN，元素1027只包含Radio ID和WLAN ID。 */
    public byte[] deleteWlan(int sequence, int radioId, int wlanId) {
        return CapwapCodec.encode(0, radioId, CapwapMessageType.WLAN_CONFIG_REQUEST, sequence,
                List.of(CapwapCodec.tlv(1027, new byte[]{(byte) radioId, (byte) wlanId})));
    }

    /**
     * RFC 5415 Radio Administrative State（Type 31）。
     * 原生 AC 在 WLAN 创建之前，会先把各 Radio 明确切到 enabled。
     * 如果射频管理态没有被拉起，后续 SSID/密码即使下发成功，也可能只停留在配置层，
     * 最终表现为 AP 返回 ACK，但空口完全不开始广播。
     *
     * @param enabled true=启用(1), false=禁用(2)
     */
    public byte[] radioAdministrativeState(int sequence, int radioId, boolean enabled) {
        return nativeConfigurationUpdate(sequence,
                CapwapCodec.tlv(31, new byte[]{(byte) radioId, (byte) (enabled ? 1 : 2)}));
    }

    /** 原生AC在每次Add WLAN成功后下发的private 0x45（Bandwidth Control）。 */
    public byte[] wlanBandwidthControl(int sequence, int radioId, int wlanId) {
        byte[] value = new byte[]{1, 0, 0, 0, 0, 0, 0, 0, 0, (byte) radioId, (byte) wlanId};
        return nativeConfigurationUpdate(sequence, TplinkVendorCodec.encode(0, 0, 0x45, value));
    }

    /**
     * 原生AC在每次Add WLAN及0x45之后下发的private 0xC0扩展配置。
     * 抓包中仅radioId和wlanId变化，其余11字节固定。
     */
    public byte[] wlanConfigurationExtension(int sequence, int radioId, int wlanId) {
        byte[] value = new byte[]{(byte) radioId, 0, 0, 0, 8, (byte) wlanId,
                0, 0, 0, 3, 2, 1, 0};
        return nativeConfigurationUpdate(sequence, TplinkVendorCodec.encode(0, 0, 0xC0, value));
    }

    /** 真实AC的配置更新统一使用CAPWAP Header Radio ID=1、WBID=1。 */
    private byte[] nativeConfigurationUpdate(int sequence, CapwapTlv... elements) {
        return CapwapCodec.encode(0, 1, CapwapMessageType.CONFIG_UPDATE_REQUEST,
                sequence, List.of(elements));
    }

    /**
     * 按原生 TP-LINK AC 抓包生成一张 Radio 的完整配置。
     *
     * <p>这条请求必须在创建 WLAN 之前发送，并且必须等待 AP 返回
     * Configuration Update Response。之前只发送 Type 31 虽然能把管理状态设置为
     * enabled，但没有配置 PHY、信道、传统速率、11ac/11ax MCS 和管理帧速率，AP
     * 因此可能接受 Add WLAN 却不启动 Beacon。</p>
     *
     * <p>当前模板逐字节来自原生 AC 的帧 166（Radio 1）和帧 174（Radio 2）：</p>
     * <ul>
     *     <li>Type 31：Radio Administrative State；</li>
     *     <li>Type 1028/1030/1041/1046：IEEE 802.11 PHY、MAC 和信道参数；</li>
     *     <li>private 0x08：Advanced Radio Parameter；</li>
     *     <li>private 0x0A：11a/11b/11g/11n Rate；</li>
     *     <li>private 0x2B：Radio 2 的 11ac Rate；</li>
     *     <li>private 0xA0：11ax Rate；</li>
     *     <li>private 0x8E：Special Frame Rate Control。</li>
     * </ul>
     *
     * <p>私有元素在该阶段使用 vendorId=0、vendorElementId=0；不能沿用 WLAN
     * private 0x63 使用的 0x12345678/0x63 外层，否则字节流与原生协议不一致。</p>
     *
     * @param sequence CAPWAP 请求序号
     * @param radioId  原生双频机型的 Radio ID，只允许 1 或 2
     * @return 完整 Configuration Update Request
     */
    public byte[] radioConfiguration(int sequence, int radioId) {
        return CapwapCodec.encode(0, 1, CapwapMessageType.CONFIG_UPDATE_REQUEST,
                sequence, radioConfigurationElements(radioId, null));
    }

    /**
     * 将完整Radio元素组按原厂顺序拆成独立请求，用于定位特定机型静默丢弃的元素。
     * 每条都进入正常ACK队列；某一元素超时后生命周期管理器会继续测试下一元素。
     */
    public List<byte[]> radioConfigurationSteps(java.util.function.IntSupplier sequence, int radioId) {
        return radioConfigurationSteps(sequence, radioId, null);
    }

    /** 根据协商数据库中的真实频段生成该Radio的稳定配置。 */
    public List<byte[]> radioConfigurationSteps(java.util.function.IntSupplier sequence,
                                                ApRadioCapability capability) {
        return radioConfigurationSteps(sequence, capability.getRadioId(), capability.getFrequency());
    }

    private List<byte[]> radioConfigurationSteps(java.util.function.IntSupplier sequence,
                                                 int radioId, String frequency) {
        List<byte[]> commands = new ArrayList<>();
        for (CapwapTlv element : radioConfigurationElements(radioId, frequency)) {
            /*
             * XAP1807现场逐项验证结果：
             * - Type 31、1028、1030、private 0x0A/0x2B/0xA0/0x8E均返回成功；
             * - Type 1041、1046和private 0x08静默丢弃，并可能促使AP重新Discovery。
             * 因此XAP1807稳定流程只发送已确认可执行的元素。其余机型若有原厂模板，
             * 仍可调用radioConfiguration()发送完整组合报文。
             */
            if (element.type() == 1041 || element.type() == 1046
                    || isPrivateElement(element, 0x08)) continue;
            commands.add(nativeConfigurationUpdate(sequence.getAsInt(), element));
        }
        return commands;
    }

    private static boolean isPrivateElement(CapwapTlv element, int privateType) {
        return element.type() == TplinkVendorCodec.CAPWAP_VENDOR_TLV
                && TplinkVendorCodec.decode(element).type() == privateType;
    }

    private List<CapwapTlv> radioConfigurationElements(int radioId, String frequency) {
        if (radioId < 1 || radioId > 255) throw new IllegalArgumentException("Radio ID越界: " + radioId);
        if (frequency == null && radioId > 2) {
            throw new IllegalArgumentException("Radio ID 1和2之外必须提供协商频段: " + radioId);
        }
        boolean fiveGhz = frequency == null ? radioId != 1
                : frequency.toUpperCase(java.util.Locale.ROOT).startsWith("5");

        byte[] phyControl = hex(String.format("%02x%s0200000000", radioId, fiveGhz ? "0024" : "0001"));
        byte[] radioConfiguration = hex(String.format("%02x00092a0000092a0000000000000000", radioId));
        byte[] channelControl = hex(String.format("%02x0000%s", radioId, fiveGhz ? "17" : "18"));
        byte[] macOperation = hex(String.format("%02x0108010000000000000064434e2000", radioId));
        byte[] advancedRadio = hex(String.format("%02x%s0201008000010100000000000a0000000000000000000000",
                radioId, fiveGhz ? "0b" : "0a"));
        byte[] legacyRates = hex(String.format("%02x0c18300000000000122448606c00000000020400000b1600000002040b1600000000000000000c1218243048606c0000000000ff1f00", radioId));
        byte[] axRates = hex(String.format("%02x001700", radioId));
        byte[] specialFrameRates = hex(String.format("%02x000100000000%s", radioId, fiveGhz ? "0c" : "0b"));

        List<CapwapTlv> elements = new ArrayList<>();
        elements.add(CapwapCodec.tlv(31, new byte[]{(byte) radioId, 1}));
        elements.add(CapwapCodec.tlv(1028, phyControl));
        elements.add(CapwapCodec.tlv(1030, radioConfiguration));
        elements.add(CapwapCodec.tlv(1041, channelControl));
        elements.add(CapwapCodec.tlv(1046, macOperation));
        elements.add(TplinkVendorCodec.encode(0, 0, 0x08, advancedRadio));
        elements.add(TplinkVendorCodec.encode(0, 0, 0x0A, legacyRates));
        if (fiveGhz) {
            elements.add(TplinkVendorCodec.encode(0, 0, 0x2B,
                    hex(String.format("%02x000b00", radioId))));
        }
        elements.add(TplinkVendorCodec.encode(0, 0, 0xA0, axRates));
        elements.add(TplinkVendorCodec.encode(0, 0, 0x8E, specialFrameRates));

        /*
         * 原生帧166和174的CAPWAP头均为00104300，即Header Radio ID=1、WBID=1。
         * 这里不能调用configurationUpdate()，因为通用方法使用Header Radio ID=0；
         * AP会直接丢弃“完整Radio元素组 + Header Radio ID=0”的请求且不返回ACK。
         * 元素内部的radioId仍分别使用1和2，用来指定实际配置的射频卡。
         */
        return elements;
    }

    public byte[] nativeTimeSync(int sequence) {
        String json = "{\"method\":\"do\",\"system\":{\"set_time\":{\"date\":\""
                + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"))
                + "\",\"time\":\"" + Instant.now().getEpochSecond() + "\"}}}";
        json = json.replace("/", "\\/");
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer value = ByteBuffer.allocate(9 + body.length);
        value.putInt(0x1a).putInt(body.length).put((byte) 0).put(body);
        return nativeConfigurationUpdate(sequence, TplinkVendorCodec.encode(0, 0, 0x83, value.array()));
    }

    /** 兼容管理接口调用；报文格式已经统一为原厂0x83格式。 */
    public byte[] timeSync(int sequence) { return nativeTimeSync(sequence); }

    private byte[] nativePrivate(int sequence, int type, String valueHex) {
        return nativeConfigurationUpdate(sequence, TplinkVendorCodec.encode(0, 0, type, hex(valueHex)));
    }

    private static byte[] hex(String value) { return HexFormat.of().parseHex(value); }

    public byte[] resetRequest(int sequence, String imageIdentifier) {
        return CapwapCodec.encode(0, 0, CapwapMessageType.RESET_REQUEST, sequence,
                List.of(CapwapCodec.tlv(25, Bytes.text(imageIdentifier))));
    }

    public byte[] requestFirmwareUpgrade(int sequence, String version) {
        return configurationUpdate(sequence, CapwapCodec.tlv(25, Bytes.text(version)));
    }

    public byte[] imageDataResponse(int sequence, int fileSize, byte[] md5) {
        return CapwapCodec.encode(0, 0, CapwapMessageType.IMAGE_DATA_RESPONSE, sequence,
                List.of(resultCode(0), CapwapCodec.tlv(26, Bytes.concat(Bytes.u32(fileSize), md5))));
    }

    public byte[] imageDataBlock(int sequence, byte[] block, boolean last) {
        return CapwapCodec.encode(0, 0, CapwapMessageType.IMAGE_DATA_REQUEST, sequence,
                List.of(CapwapCodec.tlv(24, Bytes.concat(new byte[]{(byte) (last ? 2 : 1)}, block))));
    }

    private CapwapTlv resultCode(int result) { return CapwapCodec.tlv(33, Bytes.u32(result)); }

    private static void putFixed(ByteBuffer out, String value, int length) {
        byte[] bytes = value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > length) throw new IllegalArgumentException("定长字符串超过" + length + "字节");
        out.put(bytes).put(new byte[length - bytes.length]);
    }
}

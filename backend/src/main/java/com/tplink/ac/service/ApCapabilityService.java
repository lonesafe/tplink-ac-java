package com.tplink.ac.service;

import com.tplink.ac.capwap.codec.Bytes;
import com.tplink.ac.capwap.codec.TplinkVendorCodec;
import com.tplink.ac.capwap.model.CapwapMessage;
import com.tplink.ac.domain.ApRadioCapability;
import com.tplink.ac.mapper.ApRadioCapabilityMapper;
import org.springframework.stereotype.Service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 解析并保存TP-LINK AP能力协商数据。
 *
 * <p>原厂AC把静态apdb.bin与AP在Join Request中上报的private 0x51合并成
 * apdb_nego.db。本服务实现同一职责：已理解的字段结构化入库，尚未完全命名的字段
 * 以rawHex原样保存，后续扩展解析器不会丢失历史证据。</p>
 */
@Service
public class ApCapabilityService {
    private final ApRadioCapabilityMapper mapper;
    private final ApEventService events;

    public ApCapabilityService(ApRadioCapabilityMapper mapper, ApEventService events) {
        this.mapper = mapper;
        this.events = events;
    }

    public List<ApRadioCapability> findByAp(String mac) {
        return mac == null ? List.of() : mapper.findByApMac(mac.toLowerCase());
    }

    public List<ApRadioCapability> findAll() { return mapper.findAll(); }

    /** 只在含private 0x51的报文中更新，普通心跳不会反复写库。 */
    public void observe(String apMac, CapwapMessage message) {
        if (apMac == null) return;
        for (var tlv : message.elements()) {
            if (tlv.type() != TplinkVendorCodec.CAPWAP_VENDOR_TLV) continue;
            try {
                var vendor = TplinkVendorCodec.decode(tlv);
                if (vendor.type() != 0x51) continue;
                List<ApRadioCapability> parsed = parse(apMac.toLowerCase(), vendor.value(),
                        extractHardwareVersion(message));
                if (parsed.isEmpty()) return;
                mapper.deleteByApMac(apMac.toLowerCase());
                parsed.forEach(mapper::upsert);
                events.record(apMac, "CAPABILITY_NEGOTIATED", "型号=" + parsed.get(0).getModel()
                        + "，Radio数量=" + parsed.size() + "，能力已持久化");
            } catch (IllegalArgumentException ignored) {
                // 其他厂商或损坏的私有元素不能影响Join主流程。
            }
        }
    }

    List<ApRadioCapability> parse(String apMac, byte[] value) {
        return parse(apMac, value, "unknown");
    }

    List<ApRadioCapability> parse(String apMac, byte[] value, String hardwareVersion) {
        if (value.length < 18) return List.of();
        // private 0x51固定头：版本(1) + vendor(2) + 保留(1) + modelId(4)。
        long modelId = value.length >= 8
                ? Integer.toUnsignedLong(ByteBuffer.wrap(value, 4, 4).getInt()) : 0;
        int modelStart = find(value, "TL-".getBytes(StandardCharsets.US_ASCII));
        if (modelStart < 0) return List.of();
        int modelEnd = modelStart;
        while (modelEnd < value.length && Byte.toUnsignedInt(value[modelEnd]) >= 0x20
                && Byte.toUnsignedInt(value[modelEnd]) < 0x7f) modelEnd++;
        String model = new String(value, modelStart, modelEnd - modelStart, StandardCharsets.UTF_8).trim();

        List<byte[]> radioBlocks = topLevelValues(value, Math.max(16, modelEnd), 0x07);
        List<ApRadioCapability> result = new ArrayList<>();
        for (int i = 0; i < radioBlocks.size(); i++) {
            byte[] raw = radioBlocks.get(i);
            ApRadioCapability cap = new ApRadioCapability();
            cap.setApMac(apMac); cap.setModel(model); cap.setModelId(modelId);
            cap.setHardwareVersion(hardwareVersion == null ? "unknown" : hardwareVersion); cap.setRadioId(i + 1);
            // TP-LINK双频AP通常按2.4G、5G顺序上报；原始块保留用于多频机型继续校准。
            cap.setFrequency(i == 0 ? "2.4G" : "5G");
            cap.setMaxSsid(8);
            cap.setMaxClients(unsigned16After(raw, 0x02, 128));
            cap.setMaxTxPower(unsigned16After(raw, 0x03, null));
            cap.setMinTxPower(unsigned16After(raw, 0x04, null));
            cap.setDefaultTxPower(unsigned16After(raw, 0x05, cap.getMaxTxPower()));
            cap.setDefaultBandwidth(unsigned8After(raw, 0x12, 1));
            cap.setSupport11ac(i > 0);
            cap.setAllowedChannels(i == 0 ? "1,6,11" : "36,40,44,48,149,153,157,161");
            cap.setExternalRadioCount(radioBlocks.size());
            cap.setHdAp(model.contains("HDAP"));
            cap.setTrunkSupported(false);
            cap.setRawHex(Bytes.hex(raw));
            result.add(cap);
        }
        return result;
    }

    private static String extractHardwareVersion(CapwapMessage message) {
        for (var tlv : message.elements()) {
            if (tlv.type() != 39) continue;
            byte[] value = tlv.value();
            for (int p = 0; p + 12 <= value.length; p++) {
                if (ByteBuffer.wrap(value, p, 4).getInt() != (int) TplinkVendorCodec.TPLINK_VENDOR_ID) continue;
                int type = Short.toUnsignedInt(ByteBuffer.wrap(value, p + 4, 2).getShort());
                int length = Short.toUnsignedInt(ByteBuffer.wrap(value, p + 6, 2).getShort());
                if (type == 0 && length >= 4 && p + 8 + length <= value.length) {
                    int major = Short.toUnsignedInt(ByteBuffer.wrap(value, p + 8, 2).getShort());
                    int minor = Short.toUnsignedInt(ByteBuffer.wrap(value, p + 10, 2).getShort());
                    return major + "." + minor;
                }
            }
        }
        return "unknown";
    }

    private static List<byte[]> topLevelValues(byte[] data, int start, int wantedType) {
        List<byte[]> result = new ArrayList<>();
        for (int p = start; p + 2 <= data.length;) {
            int type = Byte.toUnsignedInt(data[p]);
            int length = Byte.toUnsignedInt(data[p + 1]);
            if (p + 2 + length > data.length) { p++; continue; }
            if (type == wantedType) result.add(java.util.Arrays.copyOfRange(data, p + 2, p + 2 + length));
            p += 2 + length;
        }
        return result;
    }

    private static Integer unsigned16After(byte[] data, int type, Integer fallback) {
        for (int p = 0; p + 3 < data.length; p++) {
            if (Byte.toUnsignedInt(data[p]) == type && Byte.toUnsignedInt(data[p + 1]) == 2)
                return Short.toUnsignedInt(ByteBuffer.wrap(data, p + 2, 2).getShort());
        }
        return fallback;
    }

    private static Integer unsigned8After(byte[] data, int type, Integer fallback) {
        for (int p = 0; p + 2 < data.length; p++) {
            if (Byte.toUnsignedInt(data[p]) == type && Byte.toUnsignedInt(data[p + 1]) == 1)
                return Byte.toUnsignedInt(data[p + 2]);
        }
        return fallback;
    }

    private static int find(byte[] data, byte[] pattern) {
        outer: for (int i = 0; i <= data.length - pattern.length; i++) {
            for (int j = 0; j < pattern.length; j++) if (data[i + j] != pattern[j]) continue outer;
            return i;
        }
        return -1;
    }
}

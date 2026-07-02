package com.tplink.ac.service;

import com.tplink.ac.capwap.codec.Bytes;
import com.tplink.ac.capwap.codec.TplinkVendorCodec;
import com.tplink.ac.capwap.model.CapwapMessage;
import com.tplink.ac.capwap.model.CapwapTlv;
import com.tplink.ac.domain.AccessPoint;
import com.tplink.ac.domain.ApState;
import com.tplink.ac.mapper.AccessPointMapper;
import org.springframework.stereotype.Service;

import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/** AP身份和数据库状态管理。 */
@Service
public class AccessPointService {
    private final AccessPointMapper mapper;
    private final ApEventService events;

    public AccessPointService(AccessPointMapper mapper, ApEventService events) {
        this.mapper = mapper;
        this.events = events;
    }

    public List<AccessPoint> findAll() { return mapper.findAll(); }
    public AccessPoint findByMac(String mac) { return mapper.findByMac(mac.toLowerCase()); }

    public AccessPoint touchFromPacket(String knownMac, CapwapMessage message, InetSocketAddress remote, ApState state) {
        Identity identity = extractIdentity(message);
        String mac = identity.mac() != null ? identity.mac() : knownMac;
        if (mac == null) return null;
        AccessPoint ap = mapper.findByMac(mac);
        boolean isNew = ap == null;
        if (isNew) ap = new AccessPoint();
        ap.setMac(mac);
        ap.setSerialNumber(identity.serial());
        ap.setModel(identity.model());
        ap.setHardwareVersion(identity.hardwareVersion());
        ap.setFirmware(identity.firmware());
        ap.setName(identity.name());
        ap.setIp(remote.getAddress().getHostAddress());
        ap.setPort(remote.getPort());
        ap.setState(state);
        if (identity.radioCount() != null) ap.setRadioCount(identity.radioCount());
        ap.setLastSeen(LocalDateTime.now());
        ap.setFailureReason(null);
        if (isNew) mapper.insert(ap); else mapper.updateIdentity(ap);
        return ap;
    }

    public void state(String mac, ApState state, String reason) {
        if (mac == null) return;
        mapper.updateState(mac, state, LocalDateTime.now(), reason);
        events.record(mac, state.name(), reason == null ? "状态切换为" + state : reason);
    }

    public void delete(String mac) { mapper.deleteByMac(mac.toLowerCase()); }

    private Identity extractIdentity(CapwapMessage message) {
        String mac = null, serial = null, model = null, hardwareVersion = null, firmware = null, name = null;
        Integer radioCount = null;
        for (CapwapTlv tlv : message.elements()) {
            if (tlv.type() == 38) {
                ByteBuffer b = ByteBuffer.wrap(tlv.value());
                if (b.remaining() >= 4) b.getInt(); // Vendor ID
                while (b.remaining() >= 4) {
                    int type = Short.toUnsignedInt(b.getShort());
                    int length = Short.toUnsignedInt(b.getShort());
                    if (length > b.remaining()) break;
                    byte[] value = new byte[length]; b.get(value);
                    if (type == 1) serial = printable(value);
                    if (type == 4 && length == 6) mac = formatMac(value);
                }
            } else if (tlv.type() == 39 && tlv.value().length >= 2) {
                radioCount = Byte.toUnsignedInt(tlv.value()[1]);
                hardwareVersion = parseHardwareVersion(tlv.value());
            } else if (tlv.type() == 45) {
                name = printable(tlv.value());
            } else if (tlv.type() == 37) {
                try {
                    var vendor = TplinkVendorCodec.decode(tlv);
                    if (vendor.type() == 0x51) model = findPrintable(vendor.value(), "TL-");
                    if (vendor.type() == 0x5b) firmware = Bytes.hex(vendor.value());
                } catch (IllegalArgumentException ignored) { /* 未知厂商扩展不影响AP上线。 */ }
            }
        }
        return new Identity(mac, serial, model, hardwareVersion, firmware, name, radioCount);
    }

    /** Type 39内TP-LINK vendor subtype 0的4字节值为major/minor两个u16。 */
    private String parseHardwareVersion(byte[] value) {
        byte[] vendor = ByteBuffer.allocate(4).putInt((int) TplinkVendorCodec.TPLINK_VENDOR_ID).array();
        for (int p = 0; p + 12 <= value.length; p++) {
            if (!java.util.Arrays.equals(java.util.Arrays.copyOfRange(value, p, p + 4), vendor)) continue;
            int type = Short.toUnsignedInt(ByteBuffer.wrap(value, p + 4, 2).getShort());
            int length = Short.toUnsignedInt(ByteBuffer.wrap(value, p + 6, 2).getShort());
            if (type == 0 && length >= 4 && p + 8 + length <= value.length) {
                int major = Short.toUnsignedInt(ByteBuffer.wrap(value, p + 8, 2).getShort());
                int minor = Short.toUnsignedInt(ByteBuffer.wrap(value, p + 10, 2).getShort());
                return major + "." + minor;
            }
        }
        return null;
    }

    private String formatMac(byte[] mac) {
        StringBuilder out = new StringBuilder(17);
        for (int i = 0; i < mac.length; i++) {
            if (i > 0) out.append(':');
            out.append(String.format("%02x", mac[i] & 0xff));
        }
        return out.toString();
    }
    private String printable(byte[] value) {
        int end = 0;
        while (end < value.length && value[end] != 0) end++;
        return new String(value, 0, end, StandardCharsets.UTF_8);
    }
    private String findPrintable(byte[] value, String prefix) {
        String text = new String(value, StandardCharsets.UTF_8);
        int start = text.indexOf(prefix);
        if (start < 0) return null;
        int end = start;
        while (end < text.length() && text.charAt(end) >= 0x20 && text.charAt(end) != 0x7f) end++;
        return text.substring(start, end).replace("\u0000", "");
    }
    private record Identity(String mac, String serial, String model, String hardwareVersion,
                            String firmware, String name, Integer radioCount) {}
}

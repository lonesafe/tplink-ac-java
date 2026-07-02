package com.tplink.ac.capwap.codec;

import com.tplink.ac.capwap.model.CapwapTlv;

import java.nio.ByteBuffer;

/** TP-LINK Vendor-Specific Payload编解码。 */
public final class TplinkVendorCodec {
    public static final int CAPWAP_VENDOR_TLV = 37;
    public static final long TPLINK_VENDOR_ID = 0x12345678L;

    private TplinkVendorCodec() {}

    public static CapwapTlv encode(int privateType, byte[] value) {
        return encode(TPLINK_VENDOR_ID, 0, privateType, value);
    }

    public static CapwapTlv encode(long vendorId, int vendorElementId, int privateType, byte[] value) {
        ByteBuffer body = ByteBuffer.allocate(10 + value.length);
        body.putInt((int) vendorId);
        body.putShort((short) vendorElementId);
        body.putShort((short) privateType);
        body.putShort((short) value.length);
        body.put(value);
        return new CapwapTlv(CAPWAP_VENDOR_TLV, body.array());
    }

    public static VendorElement decode(CapwapTlv tlv) {
        if (tlv.type() != CAPWAP_VENDOR_TLV || tlv.value().length < 10) {
            throw new IllegalArgumentException("不是有效的TP-LINK私有消息元素");
        }
        ByteBuffer body = ByteBuffer.wrap(tlv.value());
        long vendorId = Integer.toUnsignedLong(body.getInt());
        int vendorElementId = Short.toUnsignedInt(body.getShort());
        int privateType = Short.toUnsignedInt(body.getShort());
        int length = Short.toUnsignedInt(body.getShort());
        if (length > body.remaining()) throw new IllegalArgumentException("私有消息元素长度越界");
        byte[] value = new byte[length];
        body.get(value);
        return new VendorElement(vendorId, vendorElementId, privateType, value);
    }

    public record VendorElement(long vendorId, int vendorElementId, int type, byte[] value) {}
}

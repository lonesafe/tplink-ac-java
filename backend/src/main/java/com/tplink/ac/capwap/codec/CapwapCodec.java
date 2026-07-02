package com.tplink.ac.capwap.codec;

import com.tplink.ac.capwap.model.CapwapMessage;
import com.tplink.ac.capwap.model.CapwapTlv;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** RFC 5415控制报文编解码器。 */
public final class CapwapCodec {
    public static final int CONTROL_HEADER_LENGTH = 16;

    private CapwapCodec() {}

    public static CapwapMessage decode(byte[] packet) {
        if (packet.length < CONTROL_HEADER_LENGTH) throw new IllegalArgumentException("CAPWAP报文过短");
        ByteBuffer in = ByteBuffer.wrap(packet);
        int preamble = Byte.toUnsignedInt(in.get());
        int word = (Byte.toUnsignedInt(in.get()) << 16) | (Byte.toUnsignedInt(in.get()) << 8) | Byte.toUnsignedInt(in.get());
        int headerLength = (word >>> 19) & 0x1f;
        int headerBytes = headerLength * 4;
        if (headerBytes < 8 || headerBytes + 8 > packet.length) {
            throw new IllegalArgumentException("CAPWAP HLEN无效: " + headerLength);
        }
        int radioId = (word >>> 14) & 0x1f;
        int bindingId = (word >>> 9) & 0x1f;
        int headerFlags = word & 0x1ff;
        in.getInt(); // 分片已由CapwapFragmentReassembler处理。
        in.position(headerBytes); // 跳过可选的Wireless/MAC头。
        int messageType = in.getInt();
        int sequence = Byte.toUnsignedInt(in.get());
        int declaredLength = Short.toUnsignedInt(in.getShort());
        int flags = Byte.toUnsignedInt(in.get());
        int elementBytes = Math.min(in.remaining(), Math.max(0, declaredLength - 3));
        int end = in.position() + elementBytes;
        List<CapwapTlv> elements = new ArrayList<>();
        while (in.position() + 4 <= end) {
            int type = Short.toUnsignedInt(in.getShort());
            int length = Short.toUnsignedInt(in.getShort());
            if (length > end - in.position()) throw new IllegalArgumentException("CAPWAP TLV长度越界: " + type);
            byte[] value = new byte[length];
            in.get(value);
            elements.add(new CapwapTlv(type, value));
        }
        return new CapwapMessage(preamble & 0x0f, radioId, bindingId, headerFlags,
                messageType, sequence, flags, List.copyOf(elements));
    }

    public static byte[] encode(int preambleType, int radioId, int messageType,
                                int sequence, List<CapwapTlv> elements) {
        int elementLength = elements.stream().mapToInt(e -> 4 + e.value().length).sum();
        ByteBuffer out = ByteBuffer.allocate(CONTROL_HEADER_LENGTH + elementLength);
        out.put((byte) (preambleType & 0x0f));
        // HLEN=2、Radio ID、WBID=1、Payload Type=1，与实机抓包一致。
        int header = (2 << 19) | ((radioId & 0x1f) << 14) | (1 << 9) | 0x100;
        out.put((byte) (header >>> 16)).put((byte) (header >>> 8)).put((byte) header);
        out.putInt(0);
        out.putInt(messageType);
        out.put((byte) sequence);
        out.putShort((short) (elementLength + 3));
        out.put((byte) 0);
        for (CapwapTlv element : elements) {
            out.putShort((short) element.type());
            out.putShort((short) element.value().length);
            out.put(element.value());
        }
        return out.array();
    }

    public static CapwapTlv tlv(int type, byte[] value) { return new CapwapTlv(type, value); }
}

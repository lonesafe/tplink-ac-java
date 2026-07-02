package com.tplink.ac.capwap.codec;

import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** 将较大的CAPWAP控制报文切分为RFC 5415分片。 */
@Component
public class CapwapFragmenter {
    private static final int FRAGMENT_PAYLOAD = 1024; // 8字节对齐，并为UDP/DTLS头留空间。
    private static final int FLAG_FRAGMENT = 0x80;
    private static final int FLAG_LAST = 0x40;
    private final AtomicInteger fragmentIds = new AtomicInteger(1);

    public List<byte[]> fragment(byte[] packet) {
        if (packet.length <= 1200) return List.of(packet);
        int word = ((packet[1] & 0xff) << 16) | ((packet[2] & 0xff) << 8) | (packet[3] & 0xff);
        int headerLength = ((word >>> 19) & 0x1f) * 4;
        if (headerLength < 8 || headerLength >= packet.length) throw new IllegalArgumentException("CAPWAP HLEN无效");
        int fragmentId = fragmentIds.updateAndGet(value -> value == 0xffff ? 1 : value + 1);
        int payloadLength = packet.length - headerLength;
        List<byte[]> result = new ArrayList<>();
        for (int offset = 0; offset < payloadLength; offset += FRAGMENT_PAYLOAD) {
            int length = Math.min(FRAGMENT_PAYLOAD, payloadLength - offset);
            boolean last = offset + length == payloadLength;
            byte[] fragment = new byte[headerLength + length];
            System.arraycopy(packet, 0, fragment, 0, headerLength);
            System.arraycopy(packet, headerLength + offset, fragment, headerLength, length);
            int fragmentWord = word | FLAG_FRAGMENT;
            if (last) fragmentWord |= FLAG_LAST; else fragmentWord &= ~FLAG_LAST;
            fragment[1] = (byte) (fragmentWord >>> 16);
            fragment[2] = (byte) (fragmentWord >>> 8);
            fragment[3] = (byte) fragmentWord;
            ByteBuffer.wrap(fragment, 4, 2).putShort((short) fragmentId);
            ByteBuffer.wrap(fragment, 6, 2).putShort((short) ((offset / 8) << 3));
            result.add(fragment);
        }
        return result;
    }
}

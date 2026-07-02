package com.tplink.ac.capwap.codec;

import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RFC 5415 CAPWAP分片重组器。
 * Fragment Offset以8字节为单位，单个重组报文最大1 MiB，超时10秒自动丢弃。
 */
@Component
public class CapwapFragmentReassembler {
    private static final int FLAG_FRAGMENT = 0x80;
    private static final int FLAG_LAST = 0x40;
    private static final int MAX_PACKET = 1024 * 1024;
    private final Map<Key, Assembly> assemblies = new ConcurrentHashMap<>();

    public Optional<byte[]> accept(String sessionKey, byte[] packet) {
        if (packet.length < 8) return Optional.empty();
        int word = ((packet[1] & 0xff) << 16) | ((packet[2] & 0xff) << 8) | (packet[3] & 0xff);
        int headerLength = ((word >>> 19) & 0x1f) * 4;
        if (headerLength < 8 || headerLength > packet.length) throw new IllegalArgumentException("分片HLEN无效");
        int flags = word & 0x1ff;
        if ((flags & FLAG_FRAGMENT) == 0) return Optional.of(packet);

        int fragmentId = Short.toUnsignedInt(ByteBuffer.wrap(packet, 4, 2).getShort());
        int offsetUnits = (Short.toUnsignedInt(ByteBuffer.wrap(packet, 6, 2).getShort()) >>> 3) & 0x1fff;
        int offset = offsetUnits * 8;
        boolean last = (flags & FLAG_LAST) != 0;
        byte[] payload = Arrays.copyOfRange(packet, headerLength, packet.length);
        if (offset + payload.length > MAX_PACKET) throw new IllegalArgumentException("CAPWAP分片重组超过1 MiB");

        Key key = new Key(sessionKey, fragmentId);
        Assembly assembly = assemblies.computeIfAbsent(key, ignored -> new Assembly());
        synchronized (assembly) {
            assembly.updatedAt = Instant.now();
            assembly.parts.put(offset, payload);
            if (offset == 0) assembly.firstHeader = Arrays.copyOf(packet, headerLength);
            if (last) assembly.totalLength = offset + payload.length;
            byte[] complete = assembly.complete();
            if (complete == null) return Optional.empty();
            assemblies.remove(key);
            return Optional.of(complete);
        }
    }

    @Scheduled(fixedDelay = 5000)
    public void cleanup() {
        Instant now = Instant.now();
        assemblies.entrySet().removeIf(entry -> Duration.between(entry.getValue().updatedAt, now).toSeconds() > 10);
    }

    private record Key(String sessionKey, int fragmentId) {}

    private static final class Assembly {
        private final TreeMap<Integer, byte[]> parts = new TreeMap<>();
        private byte[] firstHeader;
        private int totalLength = -1;
        private Instant updatedAt = Instant.now();

        private byte[] complete() {
            if (firstHeader == null || totalLength < 0) return null;
            int cursor = 0;
            ByteArrayOutputStream payload = new ByteArrayOutputStream(totalLength);
            for (var entry : parts.entrySet()) {
                if (entry.getKey() != cursor) return null;
                payload.writeBytes(entry.getValue());
                cursor += entry.getValue().length;
            }
            if (cursor != totalLength) return null;
            byte[] header = Arrays.copyOf(firstHeader, firstHeader.length);
            int word = ((header[1] & 0xff) << 16) | ((header[2] & 0xff) << 8) | (header[3] & 0xff);
            word &= ~(FLAG_FRAGMENT | FLAG_LAST);
            header[1] = (byte) (word >>> 16); header[2] = (byte) (word >>> 8); header[3] = (byte) word;
            Arrays.fill(header, 4, 8, (byte) 0);
            return Bytes.concat(header, payload.toByteArray());
        }
    }
}

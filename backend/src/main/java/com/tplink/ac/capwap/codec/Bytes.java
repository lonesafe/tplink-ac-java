package com.tplink.ac.capwap.codec;

import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** 协议层常用字节工具，统一使用大端序。 */
public final class Bytes {
    private Bytes() {}

    public static byte[] u32(long value) {
        return ByteBuffer.allocate(4).putInt((int) value).array();
    }
    public static byte[] u16(int value) {
        return ByteBuffer.allocate(2).putShort((short) value).array();
    }
    public static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
    public static byte[] ipv4(String address) {
        try { return InetAddress.getByName(address).getAddress(); }
        catch (Exception e) { throw new IllegalArgumentException("IPv4地址无效: " + address, e); }
    }
    public static byte[] concat(byte[]... values) {
        int size = 0;
        for (byte[] value : values) size += value.length;
        ByteBuffer buffer = ByteBuffer.allocate(size);
        for (byte[] value : values) buffer.put(value);
        return buffer.array();
    }
    public static String hex(byte[] value) { return HexFormat.of().formatHex(value); }
}

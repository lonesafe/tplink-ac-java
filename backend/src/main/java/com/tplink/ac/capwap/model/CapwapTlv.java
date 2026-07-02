package com.tplink.ac.capwap.model;

import java.util.Arrays;

/** 不可变CAPWAP消息元素。 */
public record CapwapTlv(int type, byte[] value) {
    public CapwapTlv {
        value = value == null ? new byte[0] : Arrays.copyOf(value, value.length);
    }
    @Override public byte[] value() { return Arrays.copyOf(value, value.length); }
}

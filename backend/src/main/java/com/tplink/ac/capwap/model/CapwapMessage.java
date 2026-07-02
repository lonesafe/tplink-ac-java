package com.tplink.ac.capwap.model;

import java.util.List;

/** 已解析的CAPWAP控制消息。 */
public record CapwapMessage(
        int preambleType,
        int radioId,
        int wirelessBindingId,
        int headerFlags,
        int messageType,
        int sequence,
        int controlFlags,
        List<CapwapTlv> elements) {
}

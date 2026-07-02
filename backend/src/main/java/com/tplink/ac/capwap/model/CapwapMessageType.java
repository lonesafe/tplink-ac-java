package com.tplink.ac.capwap.model;

/** RFC 5415控制消息类型。 */
public final class CapwapMessageType {
    private CapwapMessageType() {}
    public static final int DISCOVERY_REQUEST = 1;
    public static final int DISCOVERY_RESPONSE = 2;
    public static final int JOIN_REQUEST = 3;
    public static final int JOIN_RESPONSE = 4;
    public static final int CONFIG_STATUS_REQUEST = 5;
    public static final int CONFIG_STATUS_RESPONSE = 6;
    public static final int CONFIG_UPDATE_REQUEST = 7;
    public static final int CONFIG_UPDATE_RESPONSE = 8;
    public static final int WTP_EVENT_REQUEST = 9;
    public static final int WTP_EVENT_RESPONSE = 10;
    public static final int CHANGE_STATE_REQUEST = 11;
    public static final int CHANGE_STATE_RESPONSE = 12;
    public static final int ECHO_REQUEST = 13;
    public static final int ECHO_RESPONSE = 14;
    public static final int IMAGE_DATA_REQUEST = 15;
    public static final int IMAGE_DATA_RESPONSE = 16;
    public static final int RESET_REQUEST = 17;
    public static final int RESET_RESPONSE = 18;

    /** IEEE 802.11 Binding使用企业号13277，低8位是具体消息类型。 */
    public static final int WLAN_CONFIG_REQUEST = (13277 << 8) | 1;
    public static final int WLAN_CONFIG_RESPONSE = (13277 << 8) | 2;
}

package com.tplink.ac.domain;

/** AP生命周期状态。 */
public enum ApState {
    DISCOVERED,
    DTLS_HANDSHAKING,
    JOINING,
    CONFIGURING,
    RUN,
    OFFLINE,
    FAILED
}

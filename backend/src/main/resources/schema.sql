CREATE TABLE IF NOT EXISTS access_point (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    mac VARCHAR(17) NOT NULL UNIQUE,
    serial_number VARCHAR(64),
    model VARCHAR(128),
    hardware_version VARCHAR(32),
    firmware VARCHAR(128),
    name VARCHAR(128),
    ip VARCHAR(64),
    port INT,
    state VARCHAR(32) NOT NULL,
    radio_count INT DEFAULT 0,
    last_seen TIMESTAMP,
    first_seen TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    config_version BIGINT DEFAULT 0,
    failure_reason VARCHAR(512)
);

ALTER TABLE access_point ADD COLUMN IF NOT EXISTS hardware_version VARCHAR(32);

CREATE TABLE IF NOT EXISTS wireless_network (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    ssid VARCHAR(32) NOT NULL,
    password VARCHAR(64),
    vlan_id INT DEFAULT 1,
    radio_mask INT DEFAULT 3,
    enabled BOOLEAN DEFAULT TRUE,
    hidden BOOLEAN DEFAULT FALSE,
    security_mode VARCHAR(32) DEFAULT 'WPA2_PSK',
    version BIGINT DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ap_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ap_mac VARCHAR(17),
    event_type VARCHAR(64) NOT NULL,
    detail CLOB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ap_event_mac_time ON ap_event(ap_mac, created_at);

CREATE TABLE IF NOT EXISTS native_config_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    request_group INT NOT NULL,
    element_type INT NOT NULL,
    vendor_id BIGINT,
    vendor_element_id INT DEFAULT 0,
    private_type INT,
    value_hex CLOB NOT NULL,
    enabled BOOLEAN DEFAULT TRUE,
    sort_order INT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS ap_wlan_state (
    ap_mac VARCHAR(17) NOT NULL,
    radio_id INT NOT NULL,
    wlan_id INT NOT NULL,
    network_id BIGINT NOT NULL,
    network_version BIGINT NOT NULL,
    PRIMARY KEY(ap_mac, radio_id, wlan_id)
);

CREATE TABLE IF NOT EXISTS client_station (
    mac VARCHAR(17) NOT NULL,
    ap_mac VARCHAR(17) NOT NULL,
    radio_id INT,
    wlan_id INT,
    rssi INT,
    ip VARCHAR(64),
    last_seen TIMESTAMP,
    PRIMARY KEY(mac, ap_mac)
);

CREATE TABLE IF NOT EXISTS firmware_image (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    model VARCHAR(128),
    version VARCHAR(128),
    sha256 VARCHAR(64) NOT NULL,
    content BLOB NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- AP上线时由Join Request/private 0x51协商得到；原始能力字节必须保留以便继续逆向。
CREATE TABLE IF NOT EXISTS ap_radio_capability (
    ap_mac VARCHAR(17) NOT NULL,
    model VARCHAR(128) NOT NULL,
    model_id BIGINT,
    hardware_version VARCHAR(32),
    radio_id INT NOT NULL,
    frequency VARCHAR(16) NOT NULL,
    max_ssid INT,
    max_clients INT,
    max_tx_power INT,
    min_tx_power INT,
    default_tx_power INT,
    default_bandwidth INT,
    allowed_channels VARCHAR(512),
    support_11ac BOOLEAN,
    external_radio_count INT,
    hd_ap BOOLEAN,
    trunk_supported BOOLEAN,
    raw_hex CLOB NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY(ap_mac, radio_id)
);

CREATE INDEX IF NOT EXISTS idx_ap_radio_capability_model
    ON ap_radio_capability(model, hardware_version);

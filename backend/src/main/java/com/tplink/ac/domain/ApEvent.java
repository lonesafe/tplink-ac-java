package com.tplink.ac.domain;

import java.time.LocalDateTime;

/** AP生命周期事件。 */
public class ApEvent {
    private Long id;
    private String apMac;
    private String eventType;
    private String detail;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getApMac() { return apMac; }
    public void setApMac(String apMac) { this.apMac = apMac; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

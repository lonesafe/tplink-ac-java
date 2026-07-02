package com.tplink.ac.service;

import com.tplink.ac.domain.ApEvent;
import com.tplink.ac.mapper.ApEventMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/** 记录可审计的AP生命周期事件。 */
@Service
public class ApEventService {
    private final ApEventMapper mapper;
    public ApEventService(ApEventMapper mapper) { this.mapper = mapper; }
    public void record(String mac, String type, String detail) {
        ApEvent event = new ApEvent();
        event.setApMac(mac);
        event.setEventType(type);
        event.setDetail(detail);
        mapper.insert(event);
    }
    public List<ApEvent> recent(String mac, int limit) { return mapper.findRecent(mac, Math.min(limit, 500)); }
}

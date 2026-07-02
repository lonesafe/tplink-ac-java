package com.tplink.ac.controller;

import com.tplink.ac.domain.ApState;
import com.tplink.ac.dto.ApiResponse;
import com.tplink.ac.service.AccessPointService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import com.tplink.ac.capwap.netty.DataChannelStats;

/** 首页统计API。 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final AccessPointService accessPoints;
    private final DataChannelStats dataStats;
    public DashboardController(AccessPointService accessPoints,DataChannelStats dataStats) { this.accessPoints = accessPoints;this.dataStats=dataStats; }
    @GetMapping public ApiResponse<?> statistics() {
        var aps = accessPoints.findAll();
        var result = new LinkedHashMap<String, Object>();
        result.put("total", aps.size());
        result.put("online", aps.stream().filter(a -> a.getState() == ApState.RUN).count());
        result.put("offline", aps.stream().filter(a -> a.getState() == ApState.OFFLINE).count());
        result.put("configuring", aps.stream().filter(a -> a.getState() == ApState.CONFIGURING
                || a.getState() == ApState.JOINING || a.getState() == ApState.DTLS_HANDSHAKING).count());
        result.put("dataPackets",dataStats.packets());result.put("dataBytes",dataStats.bytes());
        return ApiResponse.ok(result);
    }
}

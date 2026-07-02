package com.tplink.ac.controller;

import com.tplink.ac.domain.AccessPoint;
import com.tplink.ac.dto.ApiResponse;
import com.tplink.ac.service.AccessPointService;
import com.tplink.ac.service.ApEventService;
import com.tplink.ac.service.ApLifecycleManager;
import com.tplink.ac.service.ApCapabilityService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** AP管理API。 */
@RestController
@RequestMapping({"/api/aps", "/api/access-points"})
public class AccessPointController {
    private final AccessPointService service;
    private final ApLifecycleManager lifecycle;
    private final ApEventService events;
    private final ApCapabilityService capabilities;

    public AccessPointController(AccessPointService service, ApLifecycleManager lifecycle,
                                 ApEventService events, ApCapabilityService capabilities) {
        this.service = service;
        this.lifecycle = lifecycle;
        this.events = events;
        this.capabilities = capabilities;
    }
    @GetMapping public ApiResponse<List<AccessPoint>> list() { return ApiResponse.ok(service.findAll()); }
    @GetMapping("/{mac}") public ApiResponse<AccessPoint> detail(@PathVariable String mac) {
        AccessPoint ap = service.findByMac(mac);
        if (ap == null) throw new IllegalArgumentException("AP不存在");
        return ApiResponse.ok(ap);
    }
    @GetMapping("/{mac}/events") public ApiResponse<?> events(@PathVariable String mac,
                                                               @RequestParam(defaultValue = "100") int limit) {
        return ApiResponse.ok(events.recent(mac, limit));
    }
    /** 返回该AP最近一次Join协商得到的逐Radio能力。 */
    @GetMapping("/{mac}/capabilities") public ApiResponse<?> capabilities(@PathVariable String mac) {
        return ApiResponse.ok(capabilities.findByAp(mac));
    }
    @PostMapping("/{mac}/sync") public ApiResponse<Void> sync(@PathVariable String mac) {
        var session = lifecycleSession(mac);
        lifecycle.pushFullConfiguration(session);
        return ApiResponse.ok();
    }
    @PostMapping("/{mac}/reboot") public ApiResponse<Void> reboot(@PathVariable String mac) {
        lifecycle.reboot(mac); return ApiResponse.ok();
    }
    @DeleteMapping("/{mac}") public ApiResponse<Void> delete(@PathVariable String mac) {
        service.delete(mac); return ApiResponse.ok();
    }

    private com.tplink.ac.capwap.session.ApSession lifecycleSession(String mac) {
        // 通过一个明确方法获取在线会话，避免Controller直接持有Netty对象。
        return lifecycle.findSession(mac);
    }
}

package com.tplink.ac.controller;

import com.tplink.ac.domain.WirelessNetwork;
import com.tplink.ac.dto.ApiResponse;
import com.tplink.ac.service.ApLifecycleManager;
import com.tplink.ac.service.WirelessNetworkService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 无线服务配置API。
 */
@RestController
@RequestMapping("/api/wireless-networks")
public class WirelessNetworkController {
    private final WirelessNetworkService service;
    private final ApLifecycleManager lifecycle;

    public WirelessNetworkController(WirelessNetworkService service, ApLifecycleManager lifecycle) {
        this.service = service;
        this.lifecycle = lifecycle;
    }

    @GetMapping
    public ApiResponse<?> list() {
        return ApiResponse.ok(service.findAll().stream().map(com.tplink.ac.dto.WirelessNetworkView::of).toList());
    }

    @PostMapping
    public ApiResponse<?> create(@RequestBody WirelessNetwork network) {
        network.setId(null);
        return ApiResponse.ok(com.tplink.ac.dto.WirelessNetworkView.of(service.save(network)));
    }

    @PutMapping("/{id}")
    public ApiResponse<?> update(@PathVariable Long id,
                                 @RequestBody WirelessNetwork network) {
        network.setId(id);
        return ApiResponse.ok(com.tplink.ac.dto.WirelessNetworkView.of(service.save(network)));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/apply")
    public ApiResponse<Void> apply() {
        lifecycle.pushAll();
        return ApiResponse.ok();
    }
}

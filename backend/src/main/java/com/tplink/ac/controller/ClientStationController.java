package com.tplink.ac.controller;

import com.tplink.ac.dto.ApiResponse;
import com.tplink.ac.service.ClientStationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 无线客户端查询API。 */
@RestController
@RequestMapping("/api/clients")
public class ClientStationController {
    private final ClientStationService service;
    public ClientStationController(ClientStationService service) { this.service = service; }
    @GetMapping public ApiResponse<?> list(@RequestParam(required = false) String apMac) {
        return ApiResponse.ok(service.findAll(apMac));
    }
}

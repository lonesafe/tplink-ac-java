package com.tplink.ac.controller;

import com.tplink.ac.dto.ApiResponse;
import com.tplink.ac.service.ApCapabilityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** AP型号及逐Radio能力管理API。 */
@RestController
@RequestMapping("/api/ap-models")
public class ApModelController {
    private final ApCapabilityService capabilities;
    public ApModelController(ApCapabilityService capabilities) { this.capabilities = capabilities; }

    @GetMapping public ApiResponse<?> list() { return ApiResponse.ok(capabilities.findAll()); }
}

package com.tplink.ac.controller;
import com.tplink.ac.domain.NativeConfigTemplate;
import com.tplink.ac.dto.ApiResponse;
import com.tplink.ac.service.NativeConfigService;
import org.springframework.web.bind.annotation.*;

/** 原生私有配置模板API，供尚未结构化的Portal、MAC过滤、Mesh等参数使用。 */
@RestController @RequestMapping("/api/native-configs")
public class NativeConfigController {
    private final NativeConfigService service;
    public NativeConfigController(NativeConfigService service){this.service=service;}
    @GetMapping public ApiResponse<?> list(){return ApiResponse.ok(service.findAll());}
    @PostMapping public ApiResponse<?> create(@RequestBody NativeConfigTemplate v){v.setId(null);return ApiResponse.ok(service.save(v));}
    @PutMapping("/{id}") public ApiResponse<?> update(@PathVariable Long id,@RequestBody NativeConfigTemplate v){v.setId(id);return ApiResponse.ok(service.save(v));}
    @DeleteMapping("/{id}") public ApiResponse<Void> delete(@PathVariable Long id){service.delete(id);return ApiResponse.ok();}
}

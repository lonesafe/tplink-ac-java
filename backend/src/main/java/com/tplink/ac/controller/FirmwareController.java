package com.tplink.ac.controller;
import com.tplink.ac.dto.ApiResponse;import com.tplink.ac.service.ApLifecycleManager;import com.tplink.ac.service.FirmwareService;
import org.springframework.web.bind.annotation.*;import org.springframework.web.multipart.MultipartFile;
@RestController @RequestMapping("/api/firmware") public class FirmwareController {
 private final FirmwareService service;private final ApLifecycleManager lifecycle;public FirmwareController(FirmwareService s,ApLifecycleManager l){service=s;lifecycle=l;}
 @GetMapping public ApiResponse<?> list(){return ApiResponse.ok(service.list());}
 @PostMapping(consumes="multipart/form-data") public ApiResponse<?> upload(@RequestParam MultipartFile file,@RequestParam String model,@RequestParam String version)throws Exception{return ApiResponse.ok(service.save(file.getOriginalFilename(),model,version,file.getBytes()));}
 @DeleteMapping("/{id}") public ApiResponse<Void> delete(@PathVariable Long id){service.delete(id);return ApiResponse.ok();}
 @PostMapping("/{id}/apply/{mac}") public ApiResponse<Void> apply(@PathVariable Long id,@PathVariable String mac){lifecycle.upgrade(mac,id);return ApiResponse.ok();}
}

package com.ehs.platform.controller;

import com.ehs.platform.common.ApiResponse;
import com.ehs.platform.entity.SysExportJob;
import com.ehs.platform.service.BizRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/records")
@RequiredArgsConstructor
public class RecordController {
    private final BizRecordService service;

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam String module, @RequestParam Map<String, String> params) {
        return ApiResponse.ok(service.list(module, params));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(service.detail(id));
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestParam String module, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(service.create(module, body));
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(service.update(id, body));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/batch")
    public ApiResponse<Map<String, Object>> batch(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(service.batch(body));
    }

    @PostMapping("/{id}/transition")
    public ApiResponse<Map<String, Object>> transition(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(service.transition(id, body));
    }

    /** 整改人提交整改描述与整改后照片，并自动流转至待审核 */
    @PostMapping("/{id}/rectify")
    public ApiResponse<Map<String, Object>> rectify(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(service.rectify(id, body));
    }

    @PostMapping("/export")
    public ApiResponse<SysExportJob> export(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(service.export(body));
    }
}

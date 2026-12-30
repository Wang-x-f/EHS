package com.ehs.platform.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ehs.platform.common.ApiResponse;
import com.ehs.platform.common.TenantContext;
import com.ehs.platform.entity.SysDict;
import com.ehs.platform.mapper.SysDictMapper;
import com.ehs.platform.meta.ModuleCatalog;
import com.ehs.platform.meta.ModuleDef;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/meta")
@RequiredArgsConstructor
public class MetaController {
    private final ModuleCatalog catalog;
    private final SysDictMapper dictMapper;

    @GetMapping("/modules")
    public ApiResponse<List<ModuleDef>> modules() { return ApiResponse.ok(catalog.all()); }

    @GetMapping("/module/{code}")
    public ApiResponse<ModuleDef> module(@PathVariable String code) {
        ModuleDef d = catalog.get(code);
        return d == null ? ApiResponse.fail(404, "模块不存在") : ApiResponse.ok(d);
    }

    @GetMapping("/menus")
    public ApiResponse<List<Map<String, Object>>> menus(@RequestParam(required = false) String hidden) {
        Set<String> hiddenSet = new HashSet<>();
        if (hidden != null && !hidden.isBlank()) hiddenSet.addAll(Arrays.asList(hidden.split(",")));
        return ApiResponse.ok(catalog.menuTree(hiddenSet));
    }

    @GetMapping("/dicts")
    public ApiResponse<Map<String, List<SysDict>>> dicts() {
        List<SysDict> all = dictMapper.selectList(new LambdaQueryWrapper<SysDict>().orderByAsc(SysDict::getSortNo));
        Map<String, List<SysDict>> map = new LinkedHashMap<>();
        for (SysDict d : all) map.computeIfAbsent(d.getDictType(), k -> new ArrayList<>()).add(d);
        return ApiResponse.ok(map);
    }
}

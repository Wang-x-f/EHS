package com.ehs.platform.meta;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** 元数据目录完整性单测：不启动 Spring，验证模块定义与状态流转配置自洽 */
class ModuleCatalogTest {
    private final ModuleCatalog catalog = new ModuleCatalog();

    @Test
    void registersCompleteAndUniqueModules() {
        assertTrue(catalog.all().size() >= 70, "应注册至少 70 个业务模块");
        Set<String> codes = new HashSet<>();
        for (ModuleDef d : catalog.all()) {
            assertTrue(codes.add(d.getCode()), "模块编码重复：" + d.getCode());
            assertNotNull(d.getName(), d.getCode() + " 缺少名称");
            assertNotNull(d.getRoute(), d.getCode() + " 缺少路由");
            assertFalse(d.getStatusTabs().isEmpty(), d.getCode() + " 缺少状态列表");
            assertFalse(d.getColumns().isEmpty(), d.getCode() + " 缺少列表列");
            assertFalse(d.getFormFields().isEmpty(), d.getCode() + " 缺少表单字段");
        }
        assertNotNull(catalog.get("hazard"), "缺少隐患模块");
    }

    @Test
    void transitionsOnlyReferenceKnownStatuses() {
        for (ModuleDef d : catalog.all()) {
            for (Map.Entry<String, List<String>> e : d.getTransitions().entrySet()) {
                assertTrue(d.getStatusTabs().contains(e.getKey()),
                        d.getCode() + " 流转起点不在状态列表：" + e.getKey());
                for (String to : e.getValue()) {
                    assertTrue(d.getStatusTabs().contains(to),
                            d.getCode() + " 流转目标不在状态列表：" + to);
                }
            }
        }
    }

    @Test
    void menuTreeIsBuilt() {
        List<Map<String, Object>> tree = catalog.menuTree(Set.of());
        assertFalse(tree.isEmpty(), "菜单树不应为空");
    }
}

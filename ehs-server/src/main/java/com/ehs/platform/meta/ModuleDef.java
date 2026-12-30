package com.ehs.platform.meta;

import lombok.Data;
import java.util.*;

@Data
public class ModuleDef {
    private String code;
    private String name;
    private String domain;
    private String menu;
    private String route;
    private String icon;
    private String description;
    private boolean hidden = false;
    private List<String> statusTabs = new ArrayList<>();
    private List<Map<String, Object>> columns = new ArrayList<>();
    private List<Map<String, Object>> filters = new ArrayList<>();
    private List<Map<String, Object>> formFields = new ArrayList<>();
    private Map<String, List<String>> transitions = new LinkedHashMap<>();
    private List<String> actions = new ArrayList<>(List.of("create", "edit", "delete", "export", "batch"));

    public ModuleDef(String code, String name, String menu, String domain, String route) {
        this.code = code;
        this.name = name;
        this.menu = menu;
        this.domain = domain;
        this.route = route;
        this.icon = "IconApps";
    }
}

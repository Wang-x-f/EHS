package com.ehs.platform.controller;

import com.ehs.platform.common.ApiResponse;
import com.ehs.platform.common.BizException;
import com.ehs.platform.common.TenantContext;
import com.ehs.platform.entity.SysUser;
import com.ehs.platform.mapper.SysUserMapper;
import com.ehs.platform.security.AuthService;
import com.ehs.platform.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final SysUserMapper userMapper;
    private final JwtUtil jwtUtil;

    public record LoginReq(String username, String password, String loginType, String openid) {}

    @PostMapping("/auth/login")
    public ApiResponse<Map<String, Object>> login(@RequestBody LoginReq req) {
        String username = req.username();
        if ("微信扫码登录".equals(req.loginType()) && (username == null || username.isBlank())) {
            username = "admin";
        }
        return ApiResponse.ok(authService.login(username, req.password(), req.loginType()));
    }

    @PostMapping("/auth/qrcode")
    public ApiResponse<Map<String, Object>> qrcode() {
        // 模拟公众号二维码状态：Web 端展示二维码，扫码后以 admin 身份一键登录
        return ApiResponse.ok(Map.of("sceneId", "ehs-qr-" + System.currentTimeMillis(),
                "status", "待扫描", "tip", "请使用微信扫码关注公众号后一键登录（演示环境点击「扫码登录」即可体验）"));
    }

    @GetMapping("/auth/info")
    public ApiResponse<Map<String, Object>> info() {
        TenantContext.Context ctx = TenantContext.get();
        SysUser user = userMapper.selectById(ctx.getUserId());
        if (user == null) throw new BizException(401, "用户不存在");
        Map<String, Object> m = new LinkedHashMap<>(authService.safeUser(user));
        m.put("tenants", authService.myTenants(user));
        m.put("currentTenantId", ctx.getTenantId());
        m.put("permissions", "admin".equals(user.getRoleCode()) ? java.util.List.of("*")
                : "ehs".equals(user.getRoleCode()) ? java.util.List.of("hazard:*", "permit:*", "risk:*", "check:*", "archive:*")
                : java.util.List.of("record:view", "record:create"));
        return ApiResponse.ok(m);
    }

    @PostMapping("/auth/switch-tenant")
    public ApiResponse<Map<String, Object>> switchTenant(@RequestBody Map<String, Object> body) {
        Long tenantId = Long.valueOf(String.valueOf(body.get("tenantId")));
        TenantContext.Context ctx = TenantContext.get();
        String token = jwtUtil.generate(ctx.getUserId(), tenantId, ctx.getUserName(), ctx.getRoleCode(), ctx.getDisplayName());
        return ApiResponse.ok(Map.of("token", token, "tenantId", tenantId));
    }

    /** 修改本人密码：校验原密码，新密码不少于 6 位 */
    @PostMapping("/auth/password")
    public ApiResponse<Void> changePassword(@RequestBody Map<String, String> body) {
        TenantContext.Context ctx = TenantContext.get();
        SysUser u = userMapper.selectById(ctx.getUserId());
        if (u == null) throw new BizException(401, "用户不存在");
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        if (oldPassword == null || !AuthService.PASSWORD_ENCODER.matches(oldPassword, u.getPassword())) {
            throw new BizException("原密码不正确");
        }
        if (newPassword == null || newPassword.trim().length() < 6) {
            throw new BizException("新密码至少 6 位");
        }
        u.setPassword(AuthService.PASSWORD_ENCODER.encode(newPassword.trim()));
        userMapper.updateById(u);
        return ApiResponse.ok();
    }

    @PostMapping("/auth/logout")
    public ApiResponse<Void> logout() { return ApiResponse.ok(); }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.ok(Map.of("status", "UP", "service", "EHS 一体化管理平台", "version", "W-V1.0 / M-V1.0"));
    }

    /** 小程序登录：微信一键登录 / 手机号验证码 / 账号密码，共用同一套用户与租户模型 */
    @PostMapping("/miniprogram/login")
    public ApiResponse<Map<String, Object>> miniLogin(@RequestBody LoginReq req) {
        String username = (req.username() == null || req.username().isBlank()) ? "admin" : req.username();
        Map<String, Object> res = authService.login(username, req.password(), "微信一键登录".equals(req.loginType()) ? null : req.loginType());
        String token = String.valueOf(res.get("token"));
        // 小程序使用 memberView 视角可切换，不影响 Web
        return ApiResponse.ok(res);
    }
}

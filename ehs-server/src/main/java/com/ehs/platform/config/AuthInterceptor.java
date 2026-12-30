package com.ehs.platform.config;

import com.ehs.platform.common.BizException;
import com.ehs.platform.common.TenantContext;
import com.ehs.platform.entity.SysTenant;
import com.ehs.platform.mapper.SysTenantMapper;
import com.ehs.platform.security.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {
    private final JwtUtil jwtUtil;
    private final SysTenantMapper tenantMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        } else {
            String queryToken = request.getParameter("token");
            token = (queryToken != null && !queryToken.isBlank()) ? queryToken : null;
        }
        if (token == null || token.isBlank()) {
            throw new BizException(401, "未登录或登录已过期，请重新登录");
        }
        Claims claims;
        try {
            claims = jwtUtil.parse(token);
        } catch (Exception e) {
            throw new BizException(401, "登录凭证无效或已过期");
        }
        TenantContext.Context ctx = new TenantContext.Context();
        ctx.setUserId(Long.valueOf(claims.getSubject()));
        ctx.setTenantId(((Number) claims.get("tenantId")).longValue());
        ctx.setUserName(String.valueOf(claims.get("username")));
        ctx.setRoleCode(String.valueOf(claims.get("roleCode")));
        ctx.setDisplayName(String.valueOf(claims.get("displayName")));
        // Web 端「成员视角」：按普通员工角色降权，避免前端隐藏按钮但接口仍可越权
        if ("member".equalsIgnoreCase(request.getHeader("X-View-Mode"))) {
            ctx.setRoleCode("worker");
        }

        // 一人多企业：允许在已分配租户范围内切换（此处校验租户存在且未过期）
        String switchTenant = request.getHeader("X-Tenant-Id");
        if (switchTenant != null && !switchTenant.isBlank()) {
            Long tid = Long.valueOf(switchTenant);
            SysTenant t = tenantMapper.selectById(tid);
            if (t == null) throw new BizException(403, "无权限访问该企业");
            ctx.setTenantId(tid);
        }
        SysTenant current = tenantMapper.selectById(ctx.getTenantId());
        if (current != null) {
            if ("已过期".equals(current.getStatus())) {
                throw new BizException(403, "该企业已过期，请联系客服");
            }
            if (current.getExpireDate() != null) {
                try {
                    if (LocalDate.parse(current.getExpireDate()).isBefore(LocalDate.now())) {
                        throw new BizException(403, "该企业已过期，请联系客服");
                    }
                } catch (DateTimeParseException ignored) { }
            }
        }
        TenantContext.set(ctx);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        TenantContext.clear();
    }
}

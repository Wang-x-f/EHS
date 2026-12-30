package com.ehs.platform.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ehs.platform.common.BizException;
import com.ehs.platform.entity.SysRole;
import com.ehs.platform.entity.SysTenant;
import com.ehs.platform.entity.SysUser;
import com.ehs.platform.mapper.SysRoleMapper;
import com.ehs.platform.mapper.SysTenantMapper;
import com.ehs.platform.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AuthService {
    public static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final SysUserMapper userMapper;
    private final SysTenantMapper tenantMapper;
    private final SysRoleMapper roleMapper;
    private final JwtUtil jwtUtil;

    public Map<String, Object> login(String username, String password, String loginType) {
        if (username == null || username.isBlank()) throw new BizException("请输入账号/手机号");
        LambdaQueryWrapper<SysUser> q = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username.trim())
                .or().eq(SysUser::getPhone, username.trim())
                .or().eq(SysUser::getRealName, username.trim());
        SysUser user = userMapper.selectOne(q);
        if (user == null) throw new BizException("账号不存在，请联系管理员");
        if ("密码登录".equals(loginType) || password != null && !password.isBlank()) {
            if (!PASSWORD_ENCODER.matches(password, user.getPassword())) {
                throw new BizException("密码错误，请重新输入");
            }
        }
        if (Integer.valueOf(0).equals(user.getActivated())) throw new BizException("账号未激活，请联系管理员");
        if ("冻结".equals(user.getStatus()) || "离职".equals(user.getStatus())) throw new BizException("账号已冻结或离职");
        user.setLastLoginAt(LocalDateTime.now());
        if (user.getFirstLoginAt() == null) user.setFirstLoginAt(LocalDateTime.now());
        userMapper.updateById(user);

        String token = jwtUtil.generate(user.getId(), user.getTenantId(), user.getUsername(),
                user.getRoleCode(), user.getRealName());
        return Map.of("token", token, "user", safeUser(user), "tenants", myTenants(user));
    }

    public Map<String, Object> safeUser(SysUser u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("tenantId", u.getTenantId());
        m.put("username", u.getUsername());
        m.put("realName", u.getRealName());
        m.put("phone", u.maskPhone());
        m.put("roleCode", u.getRoleCode());
        SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, u.getRoleCode()));
        m.put("roleName", role == null ? u.getRoleCode() : role.getName());
        m.put("groupId", u.getGroupId());
        m.put("groupName", u.getGroupName());
        m.put("position", u.getPosition());
        m.put("memberView", u.getMemberView() != null && u.getMemberView() == 1);
        m.put("mustChangePwd", u.getMustChangePwd() != null && u.getMustChangePwd() == 1);
        return m;
    }

    public List<Map<String, Object>> myTenants(SysUser user) {
        List<SysTenant> all = tenantMapper.selectList(null);
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysTenant t : all) {
            // 演示模型：主管理员可访问全部演示企业，其余用户归属自己企业及集团总部
            boolean canAccess = "admin".equals(user.getRoleCode()) || "manager".equals(user.getRoleCode())
                    || Objects.equals(t.getId(), user.getTenantId()) || Objects.equals(t.getId(), 1L);
            if (canAccess) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", t.getId());
                m.put("name", t.getName());
                m.put("shortName", t.getShortName());
                m.put("expireDate", t.getExpireDate());
                m.put("status", t.getStatus());
                result.add(m);
            }
        }
        return result;
    }
}

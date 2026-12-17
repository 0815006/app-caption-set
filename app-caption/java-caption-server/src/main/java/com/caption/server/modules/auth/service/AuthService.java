package com.caption.server.modules.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.common.security.Role;
import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/** 登录鉴权：BCrypt 校验，签发无状态 Token；不返回 password_hash。 */
@Service
public class AuthService {

    private final SysUserMapper userMapper;
    private final TokenService tokenService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(SysUserMapper userMapper, TokenService tokenService) {
        this.userMapper = userMapper;
        this.tokenService = tokenService;
    }

    public Map<String, Object> login(String username, String password) {
        SysUser user = userMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw BizException.unauthorized("用户名或密码错误");
        }
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw BizException.forbidden("账号已禁用");
        }
        Role role = Role.from(user.getRole());
        String token = tokenService.issue(user.getId(), user.getTenantId(), user.getUsername(), role);
        return Map.of(
                "token", token,
                "userId", user.getId(),
                "username", user.getUsername(),
                "displayName", user.getDisplayName(),
                "tenantId", user.getTenantId(),
                "role", role.name());
    }

    public Map<String, Object> currentUser(long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.unauthorized("用户不存在");
        }
        return Map.of(
                "userId", user.getId(),
                "username", user.getUsername(),
                "displayName", user.getDisplayName(),
                "tenantId", user.getTenantId(),
                "role", Role.from(user.getRole()).name());
    }

    /** 供开发/测试初始化用户使用（生产走独立运维流程）。 */
    public String hashPassword(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }
}

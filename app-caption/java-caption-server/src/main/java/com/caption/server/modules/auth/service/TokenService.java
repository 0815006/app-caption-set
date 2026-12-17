package com.caption.server.modules.auth.service;

import com.caption.server.common.exception.BizException;
import com.caption.server.common.security.Role;
import com.caption.server.common.time.UtcClock;
import com.caption.server.config.AuthProperties;
import com.caption.server.modules.auth.UserContext;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/** 无状态签名 Token：payload(userId|tenantId|username|role|expireAt) + HMAC-SHA256 签名。 */
@Service
public class TokenService {

    private static final String HMAC_ALG = "HmacSHA256";
    private final AuthProperties properties;

    public TokenService(AuthProperties properties) {
        this.properties = properties;
    }

    public String issue(long userId, String tenantId, String username, Role role) {
        long expireAt = UtcClock.nowMs() + properties.tokenTtlMs();
        Role effective = role == null ? Role.OPS_ENGINEER : role;
        String payload = userId + "|" + tenantId + "|" + username + "|"
                + effective.name() + "|" + expireAt;
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + sign(encoded);
    }

    public UserContext.CurrentUser verify(String token) {
        if (token == null || token.isBlank()) {
            throw BizException.unauthorized("缺少访问凭证");
        }
        int dot = token.lastIndexOf('.');
        if (dot <= 0) {
            throw BizException.unauthorized("凭证格式不正确");
        }
        String encoded = token.substring(0, dot);
        String signature = token.substring(dot + 1);
        if (!MessageDigest.isEqual(
                sign(encoded).getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8))) {
            throw BizException.unauthorized("凭证签名不正确");
        }
        String payload = new String(
                Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
        String[] parts = payload.split("\\|", -1);
        if (parts.length != 5) {
            throw BizException.unauthorized("凭证内容不正确");
        }
        long expireAt;
        long userId;
        try {
            userId = Long.parseLong(parts[0]);
            expireAt = Long.parseLong(parts[4]);
        } catch (NumberFormatException ex) {
            throw BizException.unauthorized("凭证内容不正确");
        }
        if (expireAt < UtcClock.nowMs()) {
            throw BizException.unauthorized("凭证已过期");
        }
        return new UserContext.CurrentUser(userId, parts[1], parts[2], Role.from(parts[3]));
    }

    private String sign(String encodedPayload) {
        String secret = properties.tokenSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("AUTH_TOKEN_SECRET 未配置，拒绝签发/校验凭证");
        }
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALG));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(encodedPayload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC 初始化失败", ex);
        }
    }
}

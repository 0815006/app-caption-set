package com.caption.server.config;

import com.caption.server.common.api.ErrorCode;
import com.caption.server.common.exception.BizException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 模型密钥 AES-256-GCM 加密，密文格式为 Base64(IV||CipherText)。 */
@Component
public class CaptionSecretCipher {
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public CaptionSecretCipher(@Value("${caption.secret-key:${CAPTION_SECRET_KEY:}}") String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            this.key = null;
        } else {
            byte[] raw = Base64.getDecoder().decode(base64Key.trim());
            if (raw.length != 32) {
                throw new IllegalStateException("CAPTION_SECRET_KEY 必须为 32 字节 Base64");
            }
            this.key = new SecretKeySpec(raw, "AES");
        }
    }

    public String encrypt(String plain) {
        if (plain == null || plain.isBlank()) return "";
        requireKey();
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] output = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, output, 0, iv.length);
            System.arraycopy(encrypted, 0, output, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(output);
        } catch (Exception ex) {
            throw new IllegalStateException("模型密钥加密失败", ex);
        }
    }

    public String decrypt(String encoded) {
        if (encoded == null || encoded.isBlank()) return "";
        requireKey();
        try {
            byte[] input = Base64.getDecoder().decode(encoded);
            if (input.length <= IV_LENGTH) throw new IllegalArgumentException("密文长度非法");
            byte[] iv = java.util.Arrays.copyOfRange(input, 0, IV_LENGTH);
            byte[] encrypted = java.util.Arrays.copyOfRange(input, IV_LENGTH, input.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalArgumentException("模型密钥密文校验失败", ex);
        }
    }

    private void requireKey() {
        if (key == null) {
            throw new BizException(ErrorCode.SECRET_KEY_MISSING, "未配置 CAPTION_SECRET_KEY", 500);
        }
    }
}

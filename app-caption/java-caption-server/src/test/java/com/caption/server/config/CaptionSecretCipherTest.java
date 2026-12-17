package com.caption.server.config;

import static org.assertj.core.api.Assertions.*;
import com.caption.server.common.exception.BizException;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class CaptionSecretCipherTest {
    private static final String KEY=Base64.getEncoder().encodeToString(new byte[32]);
    @Test void roundTripAndTamperDetection() {
        CaptionSecretCipher c=new CaptionSecretCipher(KEY);
        String encrypted=c.encrypt("sk-secret");
        assertThat(encrypted).isNotEqualTo("sk-secret");
        assertThat(c.decrypt(encrypted)).isEqualTo("sk-secret");
        char last=encrypted.charAt(encrypted.length()-1);
        String tampered=encrypted.substring(0,encrypted.length()-1)+(last=='A'?'B':'A');
        assertThatThrownBy(()->c.decrypt(tampered)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void missingKeyRejected() {
        CaptionSecretCipher c=new CaptionSecretCipher("");
        assertThatThrownBy(()->c.encrypt("x")).isInstanceOf(BizException.class).extracting("errorCode").isEqualTo(com.caption.server.common.api.ErrorCode.SECRET_KEY_MISSING);
    }
}

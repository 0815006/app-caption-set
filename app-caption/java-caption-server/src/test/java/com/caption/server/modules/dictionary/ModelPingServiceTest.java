package com.caption.server.modules.dictionary;

import static org.assertj.core.api.Assertions.assertThat;
import com.caption.server.config.CaptionSecretCipher;
import com.caption.server.modules.dictionary.model.entity.ModelRouting;
import com.caption.server.modules.dictionary.model.service.ModelPingService;
import java.util.Base64;
import okhttp3.mockwebserver.*;
import org.junit.jupiter.api.Test;

class ModelPingServiceTest {
    @Test void successAndUnauthorized() throws Exception {
        MockWebServer server=new MockWebServer();server.start();
        try {
            server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));
            server.enqueue(new MockResponse().setResponseCode(401).setBody("bad"));
            CaptionSecretCipher cipher=new CaptionSecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
            ModelRouting m=new ModelRouting();m.setModelName("test-model");m.setBaseUrl(server.url("/").toString());m.setApiKeyCipher(cipher.encrypt("key"));
            ModelPingService ping=new ModelPingService(cipher);
            assertThat(ping.ping(m).ok()).isTrue();
            var bad=ping.ping(m);
            assertThat(bad.ok()).isFalse();assertThat(bad.message()).contains("401");
        } finally {server.shutdown();}
    }
}

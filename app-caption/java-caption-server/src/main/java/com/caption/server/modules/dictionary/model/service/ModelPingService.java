package com.caption.server.modules.dictionary.model.service;

import com.caption.server.config.CaptionSecretCipher;
import com.caption.server.modules.dictionary.model.dto.PingResult;
import com.caption.server.modules.dictionary.model.entity.ModelRouting;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Service
public class ModelPingService {
    private final CaptionSecretCipher cipher;
    public ModelPingService(CaptionSecretCipher cipher){this.cipher=cipher;}

    public PingResult ping(ModelRouting model) {
        long start=System.nanoTime();
        try {
            String key=cipher.decrypt(model.getApiKeyCipher());
            String url=model.getBaseUrl().replaceAll("/+$","")+"/chat/completions";
            WebClient.RequestBodySpec req=WebClient.builder().build().post().uri(url)
                    .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON);
            if(!key.isBlank()) req.header("Authorization","Bearer "+key);
            req.bodyValue(Map.of("model",model.getModelName(),"messages",java.util.List.of(Map.of("role","user","content","ping")),"max_tokens",1))
                    .retrieve().toBodilessEntity().timeout(Duration.ofSeconds(10)).block();
            return new PingResult(true,Duration.ofNanos(System.nanoTime()-start).toMillis(),model.getModelName(),"连接成功");
        } catch(Exception ex) {
            String msg=ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage();
            return new PingResult(false,Duration.ofNanos(System.nanoTime()-start).toMillis(),model.getModelName(),msg);
        }
    }
}

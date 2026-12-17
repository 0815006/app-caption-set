package com.caption.server.modules.dictionary;

import static org.assertj.core.api.Assertions.*;
import com.caption.server.common.exception.BizException;
import com.caption.server.common.security.Role;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.model.dto.ModelRoutingRequest;
import com.caption.server.modules.dictionary.model.entity.*;
import com.caption.server.modules.dictionary.model.mapper.*;
import com.caption.server.modules.dictionary.model.service.ModelRoutingService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties="caption.secret-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class ModelRoutingServiceTest {
    @Autowired ModelRoutingService service;
    @Autowired ModelRoutingMapper models;
    @Autowired ModelStageBindingMapper stages;
    final UserContext.CurrentUser admin=new UserContext.CurrentUser(1L,"t-1","admin",Role.ADMIN);
    @BeforeEach void setup(){stages.delete(null);models.delete(null);}
    private ModelRoutingRequest req(String name,String key,Boolean primary){return new ModelRoutingRequest(name,"测试","gpt-test","http://localhost",key,false,10000,"",primary,true,"",BigDecimal.ZERO,BigDecimal.ZERO,0);}
    @Test void keyNeverLeaksAndEmptyUpdateKeepsIt(){
        var created=service.create(admin,req("a","sk-123",true));
        assertThat(created.hasApiKey()).isTrue();
        assertThat(service.list(admin).toString()).doesNotContain("sk-123");
        service.update(admin,created.id(),req("a2","",true));
        assertThat(service.list(admin).getFirst().hasApiKey()).isTrue();
        assertThat(service.list(admin).getFirst().name()).isEqualTo("a2");
    }
    @Test void primaryIsUniqueAndDeleteReferencedRejected(){
        var a=service.create(admin,req("a","",true));
        var b=service.create(admin,req("b","",true));
        assertThat(service.list(admin)).filteredOn(v->Boolean.TRUE.equals(v.isPrimary())).extracting(v->v.id()).containsExactly(b.id());
        ModelStageBinding bind=new ModelStageBinding();bind.setStage("REASONING");bind.setModelId(b.id());service.saveStages(admin,List.of(bind));
        assertThatThrownBy(()->service.delete(admin,b.id())).isInstanceOf(BizException.class).extracting("httpStatus").isEqualTo(409);
        assertThatThrownBy(()->service.update(admin,b.id(),req("b","",false))).isInstanceOf(BizException.class);
    }
}

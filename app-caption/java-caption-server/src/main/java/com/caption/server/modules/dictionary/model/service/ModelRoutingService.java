package com.caption.server.modules.dictionary.model.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.config.CaptionSecretCipher;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.model.dto.ModelRoutingRequest;
import com.caption.server.modules.dictionary.model.dto.ModelRoutingView;
import com.caption.server.modules.dictionary.model.entity.ModelRouting;
import com.caption.server.modules.dictionary.model.entity.ModelStageBinding;
import com.caption.server.modules.dictionary.model.mapper.ModelRoutingMapper;
import com.caption.server.modules.dictionary.model.mapper.ModelStageBindingMapper;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ModelRoutingService {
    private final ModelRoutingMapper mapper;
    private final ModelStageBindingMapper stageMapper;
    private final CaptionSecretCipher cipher;
    private final AuditService audit;

    public ModelRoutingService(ModelRoutingMapper mapper, ModelStageBindingMapper stageMapper,
            CaptionSecretCipher cipher, AuditService audit) {
        this.mapper=mapper; this.stageMapper=stageMapper; this.cipher=cipher; this.audit=audit;
    }

    public List<ModelRoutingView> list(UserContext.CurrentUser user) {
        return mapper.selectList(new LambdaQueryWrapper<ModelRouting>()
                .eq(ModelRouting::getTenantId,user.tenantId())
                .orderByDesc(ModelRouting::getIsPrimary).orderByAsc(ModelRouting::getSortOrder))
                .stream().map(this::view).toList();
    }

    public ModelRouting requireOwned(UserContext.CurrentUser user, Long id) {
        ModelRouting row=mapper.selectById(id);
        if(row==null || !user.tenantId().equals(row.getTenantId())) throw BizException.notFound("模型路由不存在");
        return row;
    }

    @Transactional
    public ModelRoutingView create(UserContext.CurrentUser user, ModelRoutingRequest req) {
        validate(req);
        ModelRouting row=new ModelRouting();
        row.setTenantId(user.tenantId()); apply(row,req,true);
        boolean primary=Boolean.TRUE.equals(req.isPrimary());
        if(primary) clearPrimary(user.tenantId());
        row.setIsPrimary(primary);
        mapper.insert(row);
        audit.record(user.userId(),"model_create","model",String.valueOf(row.getId()),"","","ok",row.getName());
        return view(row);
    }

    @Transactional
    public ModelRoutingView update(UserContext.CurrentUser user, Long id, ModelRoutingRequest req) {
        validate(req);
        ModelRouting row=requireOwned(user,id);
        boolean wantPrimary=Boolean.TRUE.equals(req.isPrimary());
        if(!wantPrimary && Boolean.TRUE.equals(row.getIsPrimary())) throw BizException.badRequest("必须保留一个主引擎");
        if(wantPrimary) clearPrimary(user.tenantId());
        apply(row,req,false); row.setIsPrimary(wantPrimary);
        mapper.updateById(row);
        audit.record(user.userId(),"model_update","model",String.valueOf(id),"","","ok",row.getName());
        return view(row);
    }

    @Transactional
    public void delete(UserContext.CurrentUser user, Long id) {
        ModelRouting row=requireOwned(user,id);
        long refs=stageMapper.selectCount(new LambdaQueryWrapper<ModelStageBinding>()
                .and(w->w.eq(ModelStageBinding::getModelId,id).or().eq(ModelStageBinding::getFallbackModelId,id)));
        if(refs>0) throw BizException.conflict("模型正被环节路由引用");
        if(Boolean.TRUE.equals(row.getIsPrimary())) {
            long other=mapper.selectCount(new LambdaQueryWrapper<ModelRouting>().eq(ModelRouting::getTenantId,user.tenantId()).ne(ModelRouting::getId,id));
            if(other>0) throw BizException.badRequest("请先切换主引擎");
        }
        mapper.deleteById(id);
        audit.record(user.userId(),"model_delete","model",String.valueOf(id),"","","ok",row.getName());
    }

    public List<ModelStageBinding> stages(UserContext.CurrentUser user) {
        return stageMapper.selectList(new LambdaQueryWrapper<ModelStageBinding>().eq(ModelStageBinding::getTenantId,user.tenantId()).orderByAsc(ModelStageBinding::getStage));
    }

    @Transactional
    public List<ModelStageBinding> saveStages(UserContext.CurrentUser user, List<ModelStageBinding> input) {
        stageMapper.delete(new LambdaQueryWrapper<ModelStageBinding>().eq(ModelStageBinding::getTenantId,user.tenantId()));
        for(ModelStageBinding b:input) {
            requireOwned(user,b.getModelId());
            if(b.getFallbackModelId()!=null) requireOwned(user,b.getFallbackModelId());
            b.setId(null); b.setTenantId(user.tenantId());
            b.setRetryCount(b.getRetryCount()==null?1:Math.max(0,b.getRetryCount()));
            b.setTimeoutSec(b.getTimeoutSec()==null?120:Math.max(1,b.getTimeoutSec()));
            stageMapper.insert(b);
        }
        return stages(user);
    }

    private void clearPrimary(String tenantId) {
        mapper.update(null,new LambdaUpdateWrapper<ModelRouting>().eq(ModelRouting::getTenantId,tenantId).set(ModelRouting::getIsPrimary,false));
    }

    private void apply(ModelRouting r,ModelRoutingRequest q,boolean creating) {
        r.setName(q.name()); r.setProviderLabel(nvl(q.providerLabel())); r.setModelName(q.modelName());
        r.setBaseUrl(nvl(q.baseUrl())); r.setTokenLimit(q.tokenLimit()==null?128000:q.tokenLimit());
        r.setChunkStrategy(nvl(q.chunkStrategy())); r.setEnabled(q.enabled()==null||q.enabled());
        r.setDescription(nvl(q.description())); r.setPriceInputPer1k(nvl(q.priceInputPer1k()));
        r.setPriceOutputPer1k(nvl(q.priceOutputPer1k())); r.setSortOrder(q.sortOrder()==null?0:q.sortOrder());
        if(Boolean.TRUE.equals(q.clearApiKey())) r.setApiKeyCipher("");
        else if(q.apiKey()!=null && !q.apiKey().isBlank()) r.setApiKeyCipher(cipher.encrypt(q.apiKey()));
        else if(creating) r.setApiKeyCipher("");
    }

    private void validate(ModelRoutingRequest q) {
        if(q.name()==null||q.name().isBlank()||q.modelName()==null||q.modelName().isBlank()) throw BizException.badRequest("名称和模型名不能为空");
    }
    private ModelRoutingView view(ModelRouting r) {
        return new ModelRoutingView(r.getId(),r.getName(),r.getProviderLabel(),r.getModelName(),r.getBaseUrl(),
                r.getApiKeyCipher()!=null&&!r.getApiKeyCipher().isBlank(),r.getTokenLimit(),r.getChunkStrategy(),
                r.getIsPrimary(),r.getEnabled(),r.getDescription(),r.getPriceInputPer1k(),r.getPriceOutputPer1k(),r.getSortOrder());
    }
    private String nvl(String s){return s==null?"":s;} private BigDecimal nvl(BigDecimal v){return v==null?BigDecimal.ZERO:v;}
}

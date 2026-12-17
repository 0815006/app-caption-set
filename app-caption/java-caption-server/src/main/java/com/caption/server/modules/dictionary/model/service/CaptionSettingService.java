package com.caption.server.modules.dictionary.model.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.model.entity.CaptionSetting;
import com.caption.server.modules.dictionary.model.mapper.CaptionSettingMapper;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CaptionSettingService {
    private final CaptionSettingMapper mapper;
    public CaptionSettingService(CaptionSettingMapper mapper){this.mapper=mapper;}

    public Map<String,String> get(UserContext.CurrentUser user) {
        Map<String,String> out=new LinkedHashMap<>();
        for(CaptionSetting s:mapper.selectList(new LambdaQueryWrapper<CaptionSetting>().in(CaptionSetting::getTenantId,"",user.tenantId()).orderByAsc(CaptionSetting::getId))) out.put(s.getSettingKey(),s.getSettingValue());
        return out;
    }

    @Transactional
    public Map<String,String> save(UserContext.CurrentUser user, Map<String,String> values) {
        for(var e:values.entrySet()) {
            CaptionSetting old=mapper.selectOne(new LambdaQueryWrapper<CaptionSetting>().eq(CaptionSetting::getTenantId,user.tenantId()).eq(CaptionSetting::getSettingKey,e.getKey()));
            if(old==null){old=new CaptionSetting();old.setTenantId(user.tenantId());old.setSettingKey(e.getKey());old.setSettingValue(e.getValue()==null?"":e.getValue());mapper.insert(old);}
            else{old.setSettingValue(e.getValue()==null?"":e.getValue());mapper.updateById(old);}
        }
        return get(user);
    }
}

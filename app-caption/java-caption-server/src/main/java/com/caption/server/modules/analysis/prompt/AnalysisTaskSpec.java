package com.caption.server.modules.analysis.prompt;

import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.*;
import com.caption.server.modules.ops.entity.OpsFile;
import com.caption.server.modules.system.entity.ManagedSystem;
import java.util.List;
import lombok.*;
@Data @Builder public class AnalysisTaskSpec {
 private AnalysisMode mode;private UserContext.CurrentUser user;private ManagedSystem system;private OpsFile file;
 private String categoryName;private String periodName;private SkillDefinition skill;private List<MetricDefinition> metrics;
 private String extraContext;private String testText;
 private Long periodId;
 public String workspaceKey(){return "tenant-"+user.tenantId()+"/system-"+system.getCode();}
}

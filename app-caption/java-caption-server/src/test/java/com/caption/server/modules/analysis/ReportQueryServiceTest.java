package com.caption.server.modules.analysis;

import static org.assertj.core.api.Assertions.*;
import com.caption.server.common.exception.BizException;
import com.caption.server.common.security.Role;
import com.caption.server.modules.analysis.entity.*;
import com.caption.server.modules.analysis.mapper.*;
import com.caption.server.modules.analysis.service.ReportQueryService;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.ops.storage.FileStorageService;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.mapper.ManagedSystemMapper;
import java.math.BigDecimal;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest @ActiveProfiles("test")
class ReportQueryServiceTest {
 @Autowired ReportQueryService query;@Autowired AnalysisReportMapper reports;@Autowired ReportMetricRowMapper rows;@Autowired CapacityLedgerEntryMapper ledger;@Autowired ManagedSystemMapper systems;@Autowired FileStorageService storage;
 final UserContext.CurrentUser user=new UserContext.CurrentUser(1L,"t-1","u",Role.ARCHITECT);
 ManagedSystem sys;AnalysisReport r1,r2;
 @BeforeEach void setup(){ledger.delete(null);rows.delete(null);reports.delete(null);systems.delete(null);sys=new ManagedSystem();sys.setTenantId("t-1");sys.setName("S");sys.setCode("SYS");sys.setTier("P1");sys.setStatus("healthy");sys.setHealthScore(80);sys.setCreatedBy(1L);systems.insert(sys);
  r1=report(80,"# 新");r2=report(70,"# 旧");row(r1,90,"cpu=90%");row(r2,70,"cpu=70%");ledger(r1,2000);ledger(r2,1000);}
 AnalysisReport report(int score,String md){var r=new AnalysisReport();r.setTenantId("t-1");r.setSystemId(sys.getId());r.setAnalysisMode("SINGLE_FILE");r.setTitle("r");r.setMarkdownReport(md);r.setHealthScore(score);r.setStatus("healthy");r.setHeadlineSummary("s");r.setCategoryId("");r.setIsBaseline(false);r.setSessionId("");r.setRunId("");r.setCreatedBy(1L);reports.insert(r);return r;}
 void row(AnalysisReport r,int sat,String v){var m=new ReportMetricRow();m.setReportId(r.getId());m.setCode("CPU");m.setName("CPU");m.setUnit("%");m.setExtractedValue(v);m.setThresholdRule(">80%");m.setSaturationPct(BigDecimal.valueOf(sat));m.setStatus("warning");m.setEvidenceNote("e");m.setSortOrder(1);rows.insert(m);}
 void ledger(AnalysisReport r,long t){var e=new CapacityLedgerEntry();e.setTenantId("t-1");e.setSystemId(sys.getId());e.setMetricCode("CPU");e.setMetricName("CPU");e.setUnit("%");e.setRawValue("x");e.setSaturationPct(BigDecimal.TEN);e.setStatus("healthy");e.setReportId(r.getId());e.setRecordedAt(t);ledger.insert(e);}
 @Test void diffTrendExportAndTenantIsolation(){var d=query.diff(user,r1.getId(),r2.getId());assertThat(d.get("healthScoreDelta")).isEqualTo(10);assertThat(query.trend(user,sys.getId(),"CPU",null,null)).extracting(CapacityLedgerEntry::getRecordedAt).containsExactly(1000L,2000L);
  assertThat(query.export(user,r1.getId())).isEqualTo("# 新");assertThat(storage.resolveSafe("reports/t-1/SYS/"+r1.getId()+".md")).exists();
  var other=new UserContext.CurrentUser(2L,"t-2","o",Role.ADMIN);assertThatThrownBy(()->query.detail(other,r1.getId())).isInstanceOf(BizException.class).extracting("httpStatus").isEqualTo(404);}
}

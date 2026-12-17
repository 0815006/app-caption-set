package com.caption.server.modules.analysis;
import static org.assertj.core.api.Assertions.*;
import com.caption.server.modules.analysis.service.*;
import org.junit.jupiter.api.Test;
class AnalysisRateLimiterTest{
 @Test void enforcesPerUserLimitAndReleases(){var l=new AnalysisRateLimiter(2,8,30);var a=l.acquire(1);var b=l.acquire(1);assertThatThrownBy(()->l.acquire(1)).isInstanceOf(RateLimitExceededException.class);a.close();var c=l.acquire(1);b.close();c.close();}
}

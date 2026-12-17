package com.caption.server.modules.analysis.service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component public class AnalysisRateLimiter {
 private final int perUser;private final int globalMax;private final int retryAfter;private final ConcurrentHashMap<Long,AtomicInteger> users=new ConcurrentHashMap<>();private final AtomicInteger global=new AtomicInteger();
 public AnalysisRateLimiter(@Value("${caption.analysis.max-concurrent-per-user:2}")int perUser,@Value("${caption.analysis.max-concurrent-global:8}")int globalMax,@Value("${caption.analysis.rate-limit-wait-seconds:30}")int retryAfter){this.perUser=perUser;this.globalMax=globalMax;this.retryAfter=retryAfter;}
 public Lease acquire(long userId){
  AtomicInteger uc=users.computeIfAbsent(userId,k->new AtomicInteger());int n=uc.incrementAndGet();if(n>perUser){uc.decrementAndGet();throw new RateLimitExceededException(retryAfter);}int g=global.incrementAndGet();if(g>globalMax){global.decrementAndGet();uc.decrementAndGet();throw new RateLimitExceededException(retryAfter);}return new Lease(()->{uc.decrementAndGet();global.decrementAndGet();});
 }
 public static final class Lease implements AutoCloseable{private final Runnable release;private boolean closed;Lease(Runnable r){release=r;}public void close(){if(!closed){closed=true;release.run();}}}
}

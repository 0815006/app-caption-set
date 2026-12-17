package com.caption.server.modules.analysis.service;
public class RateLimitExceededException extends RuntimeException{private final int retryAfter;public RateLimitExceededException(int s){super("分析并发已达上限");retryAfter=s;}public int getRetryAfter(){return retryAfter;}}

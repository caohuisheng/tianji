package com.tianji.promotion.utils;

import com.tianji.common.utils.BooleanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.concurrent.TimeUnit;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/24
 */
public class RedisLock {

    private final String key;
    private final StringRedisTemplate redisTemplate;

    public RedisLock(String key, StringRedisTemplate redisTemplate) {
        this.key = key;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 尝试获取锁
     * @param leaseTime 超时释放时间
     * @param unit 时间单位
     * @return 获取锁是否成功
     */
    public boolean tryLock(long leaseTime, TimeUnit unit){
        String value = Thread.currentThread().getName();
        Boolean res = redisTemplate.opsForValue().setIfAbsent(key, value, leaseTime, unit);
        return BooleanUtils.isTrue(res);
    }

    /**
     * 释放锁
     */
    public void unLock(){
        redisTemplate.delete(key);
    }

}

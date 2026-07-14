package com.tianji.learning.utils;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.junit.jupiter.api.Test;

import java.time.Duration;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/14
 */
public class MyTest {

    @Test
    void testCaffiene(){
        Cache<Object, Object> cache = Caffeine.newBuilder()
                .initialCapacity(0) // 容量限制
                .maximumSize(0) // 最大内存限制
                .expireAfterWrite(Duration.ofSeconds(1)) // 有效期
                .build();
        cache.put("name", "caohuisheng");
        cache.put("age", 23);
        System.out.println("name:"+cache.getIfPresent("name"));
        System.out.println("age:"+cache.getIfPresent("age"));
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        System.out.println("name:"+cache.getIfPresent("name"));
        System.out.println("age:"+cache.getIfPresent("age"));
    }

}

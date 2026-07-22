package com.tianji.learning.utils;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Set;
import java.util.TreeSet;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/14
 */
public class MyTest {

    @Test
    void testCaffeine(){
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

    void testTreeSet(){
        Set<Integer> set = new TreeSet<>((a, b) -> {
            return Integer.compare(b,a);
        });
        set.add(10);
        set.add(50);
        set.add(20);
        set.add(40);
        set.add(30);
        for (Integer num : set) {
            System.out.println(num);
        }
    }

    void testHashTable(){
        Hashtable<String, String> table = new Hashtable<>();
        table.put(null, "aaa");
        table.put("aaa", null);
    }

    void testHashSet(){
        Set<Integer> set = new HashSet<>();
        System.out.println(set.add(null));
        System.out.println(set.add(null));
        System.out.println(set.contains(null));
    }

    public static void main(String[] args) {
        new MyTest().testHashSet();
    }
}

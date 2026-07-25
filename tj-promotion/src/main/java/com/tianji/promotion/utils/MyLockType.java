package com.tianji.promotion.utils;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/25
 */
public enum MyLockType {
    REENTRANT_LOCK, //可重入锁
    FAIR_LOCK, //公平锁
    READ_LOCK, //读锁
    WRITE_LOCK, //写锁
    ;
}

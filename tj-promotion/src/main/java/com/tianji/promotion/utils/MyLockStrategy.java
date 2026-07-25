package com.tianji.promotion.utils;

import com.tianji.common.exceptions.BizIllegalException;
import org.redisson.api.RLock;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/25
 */
public enum MyLockStrategy {
    SKIP_FAST(){
        @Override
        public boolean tryLock(RLock lock, MyLock myLock) throws InterruptedException {
            return lock.tryLock(0, myLock.leaseTime(), myLock.unit());
        }
    },
    FAIL_FAST(){
        @Override
        public boolean tryLock(RLock lock, MyLock myLock) throws InterruptedException {
            boolean isLock = lock.tryLock(0, myLock.leaseTime(), myLock.unit());
            if(!isLock){
                throw new BizIllegalException("请求太频繁！");
            }
            return isLock;
        }
    },
    KEEP_TRYING(){
        @Override
        public boolean tryLock(RLock lock, MyLock myLock) throws InterruptedException {
            lock.lock(myLock.leaseTime(), myLock.unit());
            return true;
        }
    },
    SKIP_AFTER_RETRY(){
        @Override
        public boolean tryLock(RLock lock, MyLock myLock) throws InterruptedException {
            return lock.tryLock(myLock.waitTime(), myLock.leaseTime(), myLock.unit());
        }
    },
    FAIL_AFTER_RETRY(){
        @Override
        public boolean tryLock(RLock lock, MyLock myLock) throws InterruptedException {
            boolean isLock = lock.tryLock(myLock.waitTime(), myLock.leaseTime(), myLock.unit());
            if(!isLock){
                throw new BizIllegalException("请求太频繁！");
            }
            return isLock;
        }
    },
    ;

    public abstract boolean tryLock(RLock lock, MyLock myLock) throws InterruptedException;
}

package com.tianji.remark.constants;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/17
 */
public interface RedisConstants {
    /*给业务点赞的用户集合KEY前缀*/
    String LIKE_BIZ_KEY_PREFIX = "likes:set:biz:";
    /*业务点赞数统计的KEY前缀，后缀是业务类型*/
    String LIKES_TIMES_KEY_PREFIX = "likes:times:type:";
}

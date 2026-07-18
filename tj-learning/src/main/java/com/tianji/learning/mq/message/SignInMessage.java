package com.tianji.learning.mq.message;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/18
 */
@Data
@AllArgsConstructor(staticName = "of")
public class SignInMessage {
    private Long userId;
    private Integer points;
}

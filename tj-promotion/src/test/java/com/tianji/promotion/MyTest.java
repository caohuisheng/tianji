package com.tianji.promotion;

import com.tianji.promotion.utils.CodeUtil;
import org.junit.jupiter.api.Test;

import java.util.Random;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/22
 */
public class MyTest {

    @Test
    public void testCodeUtil(){
        for (int i = 1; i <= 1000; i++) {
            String code = CodeUtil.generateCode(i, new Random().nextInt(100));
            System.out.println("code = " + code);
            System.out.println("check_result = " + (CodeUtil.parseCode(code) == i));
        }
    }

}

package com.tianji.learning.utils;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/19
 */
public class TableInfoContext {

    private static final ThreadLocal<String> TL = new ThreadLocal<>();

    public static void setInfo(String info) {
        TL.set(info);
    }

    public static String getInfo() {
        return TL.get();
    }

    public static void clear(){
        TL.remove();
    }

}

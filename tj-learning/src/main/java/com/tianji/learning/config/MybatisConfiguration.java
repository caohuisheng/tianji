package com.tianji.learning.config;

import com.baomidou.mybatisplus.extension.plugins.handler.TableNameHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.DynamicTableNameInnerInterceptor;
import com.tianji.learning.utils.TableInfoContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/19
 */
@Configuration
public class MybatisConfiguration {

    /**
     * 注册动态表名拦截器
     * @return com.baomidou.mybatisplus.extension.plugins.inner.DynamicTableNameInnerInterceptor
     */
    @Bean
    public DynamicTableNameInnerInterceptor dynamicTableNameInnerInterceptor(){
        Map<String, TableNameHandler> map = new HashMap<>();
        map.put("points_board", (sql, tableName) -> TableInfoContext.getInfo());
        TableInfoContext.clear();
        return new DynamicTableNameInnerInterceptor(map);
    }

}

package com.tianji.learning.controller;

import com.tianji.learning.domain.vo.SignResultVO;
import com.tianji.learning.service.ISignRecordService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/18
 */
@RestController
@RequestMapping("/sign-records")
@Api(tags = "签到相关接口")
@RequiredArgsConstructor
public class SignRecordController {

    private final ISignRecordService signRecordService;

    @PostMapping
    @ApiOperation("完成签到")
    public SignResultVO addSignRecord(){
        return signRecordService.addSignRecord();
    }

    @GetMapping
    @ApiOperation("查询签到记录")
    public List<Integer> querySignRecord(){
        return signRecordService.querySignRecord();
    }

}

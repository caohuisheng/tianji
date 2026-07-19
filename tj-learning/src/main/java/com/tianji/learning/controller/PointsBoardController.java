package com.tianji.learning.controller;


import com.tianji.learning.domain.query.PointsBoardQuery;
import com.tianji.learning.domain.vo.PointsBoardSeasonVO;
import com.tianji.learning.domain.vo.PointsBoardVO;
import com.tianji.learning.service.IPointsBoardSeasonService;
import com.tianji.learning.service.IPointsBoardService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * <p>
 * 学霸天梯榜 前端控制器
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-18
 */
@RestController
@RequestMapping("/boards")
@RequiredArgsConstructor
@Api(tags = "积分榜相关接口")
public class PointsBoardController {

    private final IPointsBoardSeasonService seasonService;
    private final IPointsBoardService pointsBoardService;

    @GetMapping("/seasons/list")
    @ApiOperation("查询积分榜赛季列表")
    public List<PointsBoardSeasonVO> queryPointsBoardSeason() {
        return seasonService.queryPointsBoardSeason();
    }

    @GetMapping
    @ApiOperation("查询积分榜")
    public PointsBoardVO queryPointsBoardBySeason(PointsBoardQuery query) {
        return pointsBoardService.queryPointsBoardBySeason(query);
    }

}

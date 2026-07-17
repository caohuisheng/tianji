package com.tianji.remark.controller;


import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.remark.service.ILikedRecordRedisService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;
import java.util.Set;

/**
 * <p>
 * 点赞记录表 前端控制器
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-16
 */
@RestController
@RequestMapping("/likes")
@RequiredArgsConstructor
@Api(tags = "点赞相关接口")
public class LikedRecordController {

    private final ILikedRecordRedisService likedRecordService;

    @ApiOperation("点赞或取消点赞")
    @PostMapping
    public void saveLikedRecord(@RequestBody @Valid LikeRecordFormDTO formDTO){
        likedRecordService.saveLikedRecord(formDTO);
    }

    @ApiOperation("查询指定业务id的点赞状态")
    @GetMapping("list")
    public Set<Long> isBizLiked(@RequestParam("bizIds") List<Long> bizIds){
        return likedRecordService.isBizLiked(bizIds);
    }

}

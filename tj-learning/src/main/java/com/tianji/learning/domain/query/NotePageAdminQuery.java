package com.tianji.learning.domain.query;

import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.utils.DateUtils;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * <p>
 * NotePageQuery
 * </p>
 *
 * @author caohuisheng
 * @since 2026/8/31
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "笔记分页查询条件(管理端)")
public class NotePageAdminQuery extends PageQuery {
    @ApiModelProperty("课程名称关键字")
    private String name;
    @ApiModelProperty("是否隐藏")
    private Boolean hidden;
    @ApiModelProperty(value = "发布时间区间的开始时间", example = "2022-7-18 19:52:36")
    @DateTimeFormat(pattern = DateUtils.DEFAULT_DATE_TIME_FORMAT)
    private LocalDateTime beginTime;
    @DateTimeFormat(pattern = DateUtils.DEFAULT_DATE_TIME_FORMAT)
    @ApiModelProperty(value = "发布时间区间的结束时间", example = "2022-7-18 19:52:36")
    private LocalDateTime endTime;
}

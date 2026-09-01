package com.tianji.learning.domain.query;

import com.tianji.common.domain.query.PageQuery;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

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
@ApiModel(description = "笔记分页查询条件")
public class NotePageQuery extends PageQuery {
    @ApiModelProperty("课程id")
    private Long courseId;
    @ApiModelProperty("小节id")
    private Long sectionId;
    @ApiModelProperty("是否只查询我的")
    private Boolean onlyMine;
}

package com.tianji.learning.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * NoteVO
 * </p>
 *
 * @author caohuisheng
 * @since 2026/8/31
 */
@Data
@ApiModel(description = "课程笔记信息")
public class NoteAdminVO {
    @ApiModelProperty("笔记id")
    private Long id;
    @ApiModelProperty("课程名称")
    private String courseName;
    @ApiModelProperty("章节名称")
    private String chapterName;
    @ApiModelProperty("小节名称")
    private String sectionName;
    @ApiModelProperty("笔记内容")
    private String content;
    @ApiModelProperty("是否隐藏")
    private Boolean hidden;
    @ApiModelProperty("被采集次数")
    private Integer usedTimes;
    @ApiModelProperty("作者姓名")
    private String authorName;
    @ApiModelProperty("创建时间")
    private LocalDateTime createTime;

    @ApiModelProperty("分类名称")
    private String categoryNames;
    @ApiModelProperty("视频时间点")
    private Integer noteMoment;
    @ApiModelProperty("作者手机号")
    private String authorPhone;
    @ApiModelProperty("采集人列表")
    private List<String> gathers;
}

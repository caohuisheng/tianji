package com.tianji.learning.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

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
public class NoteVO {
    @ApiModelProperty("笔记id")
    private Long id;
    @ApiModelProperty("内容")
    private String content;
    @ApiModelProperty("视频时间点")
    private Integer noteMoment;
    @ApiModelProperty("是否是隐私笔记")
    private Boolean isPrivate;
    @ApiModelProperty("被采集笔记的id")
    private Long gatheredNoteId;
    @ApiModelProperty("是否是采集他人的笔记，默认false")
    private Boolean isGathered;
    @ApiModelProperty("是否被当前用户采集")
    private Boolean gathered;
    @ApiModelProperty("作者id")
    private Long authorId;
    @ApiModelProperty("作者姓名")
    private String authorName;
    @ApiModelProperty("作者头像")
    private String authorIcon;
    @ApiModelProperty("创建时间")
    private LocalDateTime createTime;
}

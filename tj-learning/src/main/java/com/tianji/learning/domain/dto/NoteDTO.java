package com.tianji.learning.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

@Data
@ApiModel(description = "笔记表单实体")
public class NoteDTO {
    @ApiModelProperty("笔记内容")
    private String content;
    @ApiModelProperty("是否是隐私笔记")
    private Boolean isPrivate;
    @ApiModelProperty("记录笔记时视频播放的时间点")
    private Integer noteMoment;
    @ApiModelProperty("课程id")
    private Long courseId;
    @ApiModelProperty("章id")
    private Long chapterId;
    @ApiModelProperty("小节id")
    private Long sectionId;
}

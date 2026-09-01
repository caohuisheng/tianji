package com.tianji.learning.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

@Data
@ApiModel(description = "编辑笔记表单实体")
public class EditNoteDTO {
    @ApiModelProperty("笔记内容")
    private String content;
    @ApiModelProperty("是否是隐私笔记")
    private Boolean isPrivate;
}

package com.tianji.exam.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * <p>
 * AddExamDTO
 * </p>
 *
 * @author caohuisheng
 * @since 2026/9/2
 */
@Data
@Accessors(chain = true)
@ApiModel(description = "提交考试记录请求体")
public class AddExamDTO {
    @ApiModelProperty(value = "课程id", example = "1578558664933920770")
    private Long courseId;
    @ApiModelProperty(value = "小节id", example = "12341")
    private Long sectionId;
    @ApiModelProperty(value = "类型，1-练习，2-考试", example = "1")
    private Integer type;
}

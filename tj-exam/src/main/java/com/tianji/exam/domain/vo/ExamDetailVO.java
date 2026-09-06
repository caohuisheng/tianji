package com.tianji.exam.domain.vo;

import com.tianji.api.dto.exam.QuestionDTO;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * <p>
 * ExamDetailVO
 * </p>
 *
 * @author caohuisheng
 * @since 2026/9/3
 */
@Data
@ApiModel("考试记录分页数据")
public class ExamDetailVO {

    @ApiModelProperty("学员答案")
    private String answer;
    @ApiModelProperty("老师评语")
    private Boolean correct;
    @ApiModelProperty("是否正确")
    private Integer score;
    @ApiModelProperty("题目")
    private QuestionDTO question;

}

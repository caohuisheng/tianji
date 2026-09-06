package com.tianji.exam.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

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
@ApiModel(description = "提交考试请求体")
public class CommitExamDTO {
    @ApiModelProperty(value = "考试记录id", example = "1578558664933920770")
    private Long id;
    @ApiModelProperty(value = "考试问题的回答列表")
    private List<QuestionAnswer> examDetails;

    @Data
    @Accessors(chain = true)
    @ApiModel(description = "考试问题的回答")
    public static class QuestionAnswer{
        @ApiModelProperty(value = "题目id", example = "1578558664933920771")
        private Long questionId;
        @ApiModelProperty(value = "题目类型", example = "1")
        private Integer questionType;
        @ApiModelProperty(value = "题目答案", example = "1,2")
        private String answer;
    }
}

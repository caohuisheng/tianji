package com.tianji.exam.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
@ApiModel(description = "添加考试记录响应体")
public class AddExamVO {

    @ApiModelProperty("考试记录id")
    private Long id;
    @ApiModelProperty("题目列表")
    private List<QuestionDetail> questions;

    @Data
    @Accessors(chain = true)
    @ApiModel(description = "考试题目详情")
    public static class QuestionDetail{
        @ApiModelProperty("题目id")
        private Long id;
        @ApiModelProperty("难易度，1-简单，2-中等，3-困难")
        private Integer difficulty;
        @ApiModelProperty("题目名称")
        private String name;
        @ApiModelProperty("选择题的选项")
        private List<String> options;
        @ApiModelProperty("本题分数")
        private Integer score;
        @ApiModelProperty("题目类型，1-单选题，2-多选题，3-不定项选择题，4-判断题")
        private Integer type;
    }
}

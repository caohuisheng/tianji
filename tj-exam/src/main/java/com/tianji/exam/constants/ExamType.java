package com.tianji.exam.constants;

import com.tianji.common.enums.BaseEnum;
import lombok.Getter;

@Getter
public enum ExamType implements BaseEnum {
    // 1：单选题，2：多选题，3：不定向选择题，4：判断题，5：主观题
    EXERCISE(1, "练习"),
    EXAM(2, "考试"),
    ;
    int value;
    String desc;

    ExamType(int value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    public static ExamType of(Integer value){
        if (value == null) {
            return null;
        }
        for (ExamType status : values()) {
            if (status.equalsValue(value)) {
                return status;
            }
        }
        return null;
    }
}

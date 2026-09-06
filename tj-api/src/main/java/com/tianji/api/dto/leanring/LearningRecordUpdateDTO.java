package com.tianji.api.dto.leanring;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor(staticName = "of")
public class LearningRecordUpdateDTO {
    private Long courseId;
    private Long sectionId;
    private Long userId;
}
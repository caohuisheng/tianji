package com.tianji.learning.service;

import com.tianji.learning.domain.vo.SignResultVO;

import java.util.List;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/18
 */

public interface ISignRecordService {

    SignResultVO addSignRecord();

    List<Integer> querySignRecord();

}

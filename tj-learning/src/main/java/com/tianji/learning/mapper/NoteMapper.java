package com.tianji.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tianji.learning.domain.po.Note;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author caohuisheng
 * @since 2026-08-31
 */
public interface NoteMapper extends BaseMapper<Note> {

    List<Map<String, Object>> getGatheredCount(@Param("noteIds") List<Long> noteIds);

}

package com.ljw.life.mapper;

import com.ljw.life.entity.WeeklyReport;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface WeeklyReportMapper {

    @Insert("INSERT INTO weekly_report(user_id, week_start, content) VALUES(#{userId}, #{weekStart}, #{content}) " +
            "ON DUPLICATE KEY UPDATE content = #{content}")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int upsert(WeeklyReport r);

    @Select("SELECT * FROM weekly_report WHERE user_id = #{userId} ORDER BY week_start DESC LIMIT #{limit}")
    List<WeeklyReport> listRecent(Long userId, int limit);
}

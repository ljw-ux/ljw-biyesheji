package com.ljw.life.mapper;

import com.ljw.life.entity.HealthRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface HealthRecordMapper {

    /** 每日一条：upsert 更新当日打卡（exerciseMinutes 由服务层用运动明细合计回填） */
    @Insert("INSERT INTO health_record(user_id, record_date, exercise_minutes, sleep_hours, mood_level, diet_note, " +
            "exercises, diet, mood_tag, mood_note, bed_time, wake_time) " +
            "VALUES(#{userId}, #{recordDate}, #{exerciseMinutes}, #{sleepHours}, #{moodLevel}, #{dietNote}, " +
            "#{exercises}, #{diet}, #{moodTag}, #{moodNote}, #{bedTime}, #{wakeTime}) " +
            "ON DUPLICATE KEY UPDATE exercise_minutes = #{exerciseMinutes}, sleep_hours = #{sleepHours}, " +
            "mood_level = #{moodLevel}, diet_note = #{dietNote}, exercises = #{exercises}, diet = #{diet}, " +
            "mood_tag = #{moodTag}, mood_note = #{moodNote}, bed_time = #{bedTime}, wake_time = #{wakeTime}")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int upsert(HealthRecord r);

    @Select("SELECT * FROM health_record WHERE user_id = #{userId} AND record_date = #{date}")
    HealthRecord findByDate(Long userId, LocalDate date);

    @Select("SELECT * FROM health_record WHERE user_id = #{userId} AND record_date >= #{start} AND record_date < #{end} " +
            "ORDER BY record_date DESC")
    List<HealthRecord> listRange(Long userId, LocalDate start, LocalDate end);

    /** 最近 N 天内打过卡的用户（规则提醒扫描范围） */
    @Select("SELECT DISTINCT user_id FROM health_record WHERE record_date >= #{since}")
    List<Long> listActiveUsers(LocalDate since);
}

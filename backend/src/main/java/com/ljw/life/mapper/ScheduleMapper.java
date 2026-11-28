package com.ljw.life.mapper;

import com.ljw.life.entity.Schedule;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ScheduleMapper {

    @Insert("INSERT INTO schedule(user_id, title, description, start_time, end_time, remind_minutes) " +
            "VALUES(#{userId}, #{title}, #{description}, #{startTime}, #{endTime}, #{remindMinutes})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Schedule s);

    @Update("UPDATE schedule SET title = #{title}, description = #{description}, start_time = #{startTime}, " +
            "end_time = #{endTime}, remind_minutes = #{remindMinutes} WHERE id = #{id} AND user_id = #{userId}")
    int update(Schedule s);

    @Delete("DELETE FROM schedule WHERE id = #{id} AND user_id = #{userId}")
    int delete(Long id, Long userId);

    @Select("SELECT * FROM schedule WHERE id = #{id} AND user_id = #{userId}")
    Schedule findById(Long id, Long userId);

    @Select("SELECT * FROM schedule WHERE user_id = #{userId} AND start_time >= #{monthStart} AND start_time < #{monthEnd} ORDER BY start_time")
    List<Schedule> listMonth(Long userId, LocalDateTime monthStart, LocalDateTime monthEnd);

    @Select("SELECT * FROM schedule WHERE user_id = #{userId} AND start_time >= #{dayStart} AND start_time < #{dayEnd} ORDER BY start_time")
    List<Schedule> listDay(Long userId, LocalDateTime dayStart, LocalDateTime dayEnd);

    @Update("UPDATE schedule SET status = #{status} WHERE id = #{id} AND user_id = #{userId}")
    int updateStatus(Long id, Long userId, Integer status);

    /** 到点提醒扫描：待开始且"开始时间-提前提醒分钟"已到达的日程 */
    @Select("SELECT * FROM schedule WHERE status = 0 AND start_time >= #{now} " +
            "AND DATE_SUB(start_time, INTERVAL remind_minutes MINUTE) <= #{now}")
    List<Schedule> scanDueReminders(LocalDateTime now);
}

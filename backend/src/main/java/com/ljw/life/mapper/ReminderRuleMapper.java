package com.ljw.life.mapper;

import com.ljw.life.entity.ReminderRule;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ReminderRuleMapper {

    @Insert("INSERT INTO reminder_rule(user_id, type, config, enabled) VALUES(#{userId}, #{type}, #{config}, #{enabled})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ReminderRule r);

    @Select("SELECT * FROM reminder_rule WHERE user_id = #{userId} ORDER BY created_at DESC")
    List<ReminderRule> listByUser(Long userId);

    @Select("SELECT * FROM reminder_rule WHERE type = 'custom' AND enabled = 1")
    List<ReminderRule> listEnabledCustom();

    @Select("SELECT * FROM reminder_rule WHERE id = #{id} AND user_id = #{userId}")
    ReminderRule findById(Long id, Long userId);

    @Update("UPDATE reminder_rule SET type = #{type}, config = #{config}, enabled = #{enabled} WHERE id = #{id} AND user_id = #{userId}")
    int update(ReminderRule r);

    @Delete("DELETE FROM reminder_rule WHERE id = #{id} AND user_id = #{userId}")
    int delete(Long id, Long userId);
}

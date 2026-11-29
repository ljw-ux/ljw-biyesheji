package com.ljw.life.mapper;

import com.ljw.life.entity.Notification;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface NotificationMapper {

    @Insert("INSERT INTO notification(user_id, type, title, content, source) VALUES(#{userId}, #{type}, #{title}, #{content}, #{source})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Notification n);

    @Select("SELECT * FROM notification WHERE user_id = #{userId} ORDER BY created_at DESC LIMIT #{offset}, 20")
    List<Notification> listByUser(Long userId, int offset);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId} AND is_read = 0")
    int countUnread(Long userId);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId}")
    int countByUser(Long userId);

    @Update("UPDATE notification SET is_read = 1 WHERE id = #{id} AND user_id = #{userId}")
    int markRead(Long id, Long userId);

    @Update("UPDATE notification SET is_read = 1 WHERE user_id = #{userId} AND is_read = 0")
    int markAllRead(Long userId);
}

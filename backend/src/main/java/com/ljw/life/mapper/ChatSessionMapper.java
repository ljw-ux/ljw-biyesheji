package com.ljw.life.mapper;

import com.ljw.life.entity.ChatSession;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ChatSessionMapper {

    @Insert("INSERT INTO chat_session(user_id, type, title) VALUES(#{userId}, #{type}, #{title})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ChatSession s);

    @Select("SELECT * FROM chat_session WHERE user_id = #{userId} AND type = #{type} " +
            "ORDER BY id DESC")
    List<ChatSession> listByUser(Long userId, String type);

    @Select("SELECT * FROM chat_session WHERE id = #{id} AND user_id = #{userId}")
    ChatSession findById(Long id, Long userId);

    @Update("UPDATE chat_session SET title = #{title} WHERE id = #{id} AND user_id = #{userId}")
    int updateTitle(Long id, Long userId, String title);

    @Delete("DELETE FROM chat_session WHERE id = #{id} AND user_id = #{userId}")
    int delete(Long id, Long userId);
}

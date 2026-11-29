package com.ljw.life.mapper;

import com.ljw.life.entity.ChatMessage;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ChatMessageMapper {

    @Insert("INSERT INTO chat_message(session_id, role, content, citations) " +
            "VALUES(#{sessionId}, #{role}, #{content}, #{citations})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ChatMessage m);

    @Select("SELECT * FROM chat_message WHERE session_id = #{sessionId} ORDER BY id ASC")
    List<ChatMessage> listBySession(Long sessionId);

    /** 最近 N 条（倒序取用） */
    @Select("SELECT * FROM chat_message WHERE session_id = #{sessionId} ORDER BY id DESC LIMIT #{limit}")
    List<ChatMessage> listRecent(Long sessionId, int limit);

    @Select("SELECT * FROM chat_message WHERE session_id = #{sessionId} AND role = #{role} " +
            "ORDER BY id DESC LIMIT 1")
    ChatMessage findLastByRole(Long sessionId, String role);

    @Delete("DELETE FROM chat_message WHERE session_id = #{sessionId}")
    int deleteBySession(@Param("sessionId") Long sessionId);

    @Delete("DELETE FROM chat_message WHERE id = #{id} AND session_id = #{sessionId}")
    int deleteById(@Param("id") Long id, @Param("sessionId") Long sessionId);
}

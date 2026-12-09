package com.ljw.life.mapper;

import com.ljw.life.entity.Diary;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface DiaryMapper {

    @Insert("INSERT INTO diary(user_id, title, content_html, content_text) VALUES(#{userId}, #{title}, #{contentHtml}, #{contentText})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Diary d);

    @Update("UPDATE diary SET title = #{title}, content_html = #{contentHtml}, content_text = #{contentText} " +
            "WHERE id = #{id} AND user_id = #{userId}")
    int update(Diary d);

    @Delete("DELETE FROM diary WHERE id = #{id} AND user_id = #{userId}")
    int delete(Long id, Long userId);

    @Select("SELECT * FROM diary WHERE id = #{id} AND user_id = #{userId}")
    Diary findById(Long id, Long userId);

    /** 关键词检索：标题或纯文本内容命中，按时间倒序（列表纯文字展示，不返回 content_html） */
    @Select("<script>SELECT id, user_id, title, content_text, created_at, updated_at FROM diary WHERE user_id = #{userId}" +
            "<if test='keyword != null and keyword != \"\"'> AND (title LIKE CONCAT('%', #{keyword}, '%') OR content_text LIKE CONCAT('%', #{keyword}, '%'))</if>" +
            " ORDER BY updated_at DESC LIMIT 100</script>")
    List<Diary> search(Long userId, String keyword);
}

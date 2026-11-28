package com.ljw.life.mapper;

import com.ljw.life.entity.Todo;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface TodoMapper {

    @Insert("INSERT INTO todo(user_id, title, priority, due_date, sort_order) " +
            "VALUES(#{userId}, #{title}, #{priority}, #{dueDate}, #{sortOrder})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Todo t);

    @Update("UPDATE todo SET title = #{title}, priority = #{priority}, due_date = #{dueDate}, sort_order = #{sortOrder} " +
            "WHERE id = #{id} AND user_id = #{userId}")
    int update(Todo t);

    @Update("UPDATE todo SET status = #{status} WHERE id = #{id} AND user_id = #{userId}")
    int updateStatus(Long id, Long userId, Integer status);

    @Delete("DELETE FROM todo WHERE id = #{id} AND user_id = #{userId}")
    int delete(Long id, Long userId);

    @Select("SELECT * FROM todo WHERE id = #{id} AND user_id = #{userId}")
    Todo findById(Long id, Long userId);

    @Select("<script>SELECT * FROM todo WHERE user_id = #{userId}" +
            "<if test='status != null'> AND status = #{status}</if>" +
            " ORDER BY status ASC, priority DESC, sort_order ASC, due_date ASC, id DESC</script>")
    List<Todo> listByUser(Long userId, Integer status);

    @Select("SELECT COUNT(*) AS total, SUM(status = 1) AS done FROM todo WHERE user_id = #{userId}")
    Map<String, Object> countStats(Long userId);
}

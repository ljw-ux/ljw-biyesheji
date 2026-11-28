package com.ljw.life.mapper;

import com.ljw.life.entity.ExpenseCategory;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ExpenseCategoryMapper {

    @Insert("INSERT INTO expense_category(user_id, name, sort) VALUES(#{userId}, #{name}, #{sort})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ExpenseCategory c);

    @Update("UPDATE expense_category SET name = #{name}, sort = #{sort} WHERE id = #{id} AND user_id = #{userId}")
    int update(ExpenseCategory c);

    @Delete("DELETE FROM expense_category WHERE id = #{id} AND user_id = #{userId}")
    int delete(Long id, Long userId);

    @Select("SELECT * FROM expense_category WHERE id = #{id} AND user_id = #{userId}")
    ExpenseCategory findById(Long id, Long userId);

    @Select("SELECT * FROM expense_category WHERE user_id = #{userId} ORDER BY sort ASC, id ASC")
    List<ExpenseCategory> listByUser(Long userId);

    @Select("SELECT COUNT(*) FROM expense_category WHERE user_id = #{userId} AND name = #{name}")
    int countByName(Long userId, String name);
}

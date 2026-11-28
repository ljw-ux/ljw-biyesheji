package com.ljw.life.mapper;

import com.ljw.life.entity.Budget;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BudgetMapper {

    /** 每用户每月一条，upsert */
    @Insert("INSERT INTO budget(user_id, month, total_amount, category_json) " +
            "VALUES(#{userId}, #{month}, #{totalAmount}, #{categoryJson}) " +
            "ON DUPLICATE KEY UPDATE total_amount = #{totalAmount}, category_json = #{categoryJson}")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int upsert(Budget b);

    @Select("SELECT * FROM budget WHERE user_id = #{userId} AND month = #{month}")
    Budget find(Long userId, String month);
}

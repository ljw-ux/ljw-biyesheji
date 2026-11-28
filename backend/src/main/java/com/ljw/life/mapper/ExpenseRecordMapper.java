package com.ljw.life.mapper;

import com.ljw.life.entity.ExpenseRecord;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface ExpenseRecordMapper {

    @Insert("INSERT INTO expense_record(user_id, type, amount, category_id, note, record_date) " +
            "VALUES(#{userId}, #{type}, #{amount}, #{categoryId}, #{note}, #{recordDate})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ExpenseRecord r);

    @Delete("DELETE FROM expense_record WHERE id = #{id} AND user_id = #{userId}")
    int delete(Long id, Long userId);

    @Select("SELECT * FROM expense_record WHERE id = #{id} AND user_id = #{userId}")
    ExpenseRecord findById(Long id, Long userId);

    @Select("<script>SELECT * FROM expense_record WHERE user_id = #{userId}" +
            "<if test='month != null'> AND DATE_FORMAT(record_date, '%Y-%m') = #{month}</if>" +
            "<if test='type != null'> AND type = #{type}</if>" +
            "<if test='categoryId != null'> AND category_id = #{categoryId}</if>" +
            " ORDER BY record_date DESC, id DESC LIMIT #{offset}, 15</script>")
    List<ExpenseRecord> list(@Param("userId") Long userId, @Param("month") String month,
                             @Param("type") Integer type, @Param("categoryId") Long categoryId,
                             @Param("offset") int offset);

    @Select("<script>SELECT COUNT(*) FROM expense_record WHERE user_id = #{userId}" +
            "<if test='month != null'> AND DATE_FORMAT(record_date, '%Y-%m') = #{month}</if>" +
            "<if test='type != null'> AND type = #{type}</if>" +
            "<if test='categoryId != null'> AND category_id = #{categoryId}</if>" +
            "</script>")
    int count(@Param("userId") Long userId, @Param("month") String month,
              @Param("type") Integer type, @Param("categoryId") Long categoryId);

    /** 区间收支合计 */
    @Select("SELECT type, SUM(amount) AS total FROM expense_record " +
            "WHERE user_id = #{userId} AND record_date >= #{start} AND record_date < #{end} GROUP BY type")
    List<Map<String, Object>> sumByType(Long userId, LocalDate start, LocalDate end);

    /** 区间分类支出合计（type=2） */
    @Select("SELECT category_id AS categoryId, SUM(amount) AS total FROM expense_record " +
            "WHERE user_id = #{userId} AND type = 2 AND record_date >= #{start} AND record_date < #{end} " +
            "AND category_id IS NOT NULL GROUP BY category_id")
    List<Map<String, Object>> sumExpenseByCategory(Long userId, LocalDate start, LocalDate end);

    /** 有预算且当月有支出的用户（超支扫描用） */
    @Select("SELECT b.user_id AS userId, b.month, b.total_amount AS totalAmount, b.category_json AS categoryJson " +
            "FROM budget b WHERE b.month = #{month}")
    List<Map<String, Object>> listBudgets(String month);
}

package com.ljw.life.mapper;

import com.ljw.life.entity.KnowledgeDocument;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface KnowledgeDocumentMapper {

    @Insert("INSERT INTO knowledge_document(user_id, filename, chunk_count, status) " +
            "VALUES(#{userId}, #{filename}, #{chunkCount}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(KnowledgeDocument d);

    @Select("SELECT * FROM knowledge_document WHERE id = #{id} AND user_id = #{userId}")
    KnowledgeDocument findById(Long id, Long userId);

    @Select("SELECT * FROM knowledge_document WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC")
    List<KnowledgeDocument> listByUser(Long userId);

    @Update("UPDATE knowledge_document SET status = #{status}, chunk_count = #{chunkCount} " +
            "WHERE id = #{id} AND user_id = #{userId}")
    int updateStatus(Long id, Long userId, String status, int chunkCount);

    @Delete("DELETE FROM knowledge_document WHERE id = #{id} AND user_id = #{userId}")
    int delete(Long id, Long userId);
}

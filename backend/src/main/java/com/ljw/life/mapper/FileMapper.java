package com.ljw.life.mapper;

import com.ljw.life.entity.FileInfo;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FileMapper {

    @Insert("INSERT INTO `file`(user_id, filename, path, content_type, size, biz_type) VALUES(#{userId}, #{filename}, #{path}, #{contentType}, #{size}, #{bizType})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(FileInfo f);

    @Select("SELECT * FROM `file` WHERE id = #{id} AND user_id = #{userId}")
    FileInfo findById(Long id, Long userId);
}

package com.ljw.life.service;

import com.ljw.life.common.BizException;
import com.ljw.life.entity.FileInfo;
import com.ljw.life.mapper.FileMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;

/**
 * 本地磁盘文件存储：D:/life-files/{bizType}/{userId}/{uuid.ext}
 */
@Slf4j
@Service
public class FileService {

    private static final Set<String> ALLOWED_BIZ = Set.of("avatar", "diary", "kb");

    private final FileMapper fileMapper;
    private final String root;

    public FileService(FileMapper fileMapper,
                       @Value("${life.file.root:D:/life-files}") String root) {
        this.fileMapper = fileMapper;
        this.root = root;
    }

    public FileInfo upload(Long userId, String bizType, MultipartFile mf) {
        if (!ALLOWED_BIZ.contains(bizType)) {
            throw new BizException("不支持的文件业务类型");
        }
        String original = mf.getOriginalFilename() == null ? "file" : mf.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) {
            ext = original.substring(dot).toLowerCase();
        }
        if (ext.length() > 10 || !ext.matches("\\.[a-z0-9]+")) {
            ext = ".bin";
        }
        String stored = UUID.randomUUID().toString().replace("-", "") + ext;
        Path dir = Paths.get(root, bizType, String.valueOf(userId));
        try {
            Files.createDirectories(dir);
            mf.transferTo(dir.resolve(stored).toFile());
        } catch (IOException e) {
            throw new BizException("文件保存失败：" + e.getMessage());
        }
        FileInfo f = new FileInfo();
        f.setUserId(userId);
        f.setFilename(original);
        f.setPath(bizType + "/" + userId + "/" + stored);
        f.setContentType(mf.getContentType());
        f.setSize(mf.getSize());
        f.setBizType(bizType);
        fileMapper.insert(f);
        return f;
    }

    /** 读取文件内容（校验归属） */
    public LoadedFile load(Long userId, Long fileId) {
        FileInfo f = fileMapper.findById(fileId, userId);
        if (f == null) {
            throw new BizException("文件不存在");
        }
        try {
            byte[] bytes = Files.readAllBytes(Paths.get(root, f.getPath()));
            return new LoadedFile(f, bytes);
        } catch (IOException e) {
            throw new BizException("文件读取失败");
        }
    }

    public record LoadedFile(FileInfo info, byte[] bytes) {
    }
}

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

    /** 定位文件（校验归属），返回路径供流式读取（大文件避免一次性载入内存） */
    public LoadedFileInfo locate(Long userId, Long fileId) {
        FileInfo f = fileMapper.findById(fileId, userId);
        if (f == null) {
            throw new BizException("文件不存在");
        }
        Path path = Paths.get(root, f.getPath());
        if (!Files.exists(path)) {
            throw new BizException("文件不存在");
        }
        return new LoadedFileInfo(f, path);
    }

    public record LoadedFileInfo(FileInfo info, Path path) {
    }

    /** 读取文件内容（校验归属） */
    public LoadedFile load(Long userId, Long fileId) {
        LoadedFileInfo lf = locate(userId, fileId);
        try {
            return new LoadedFile(lf.info(), Files.readAllBytes(lf.path()));
        } catch (IOException e) {
            throw new BizException("文件读取失败");
        }
    }

    /** 读取缩略图（仅图片生成 480px 缓存图，非图片/生成失败时回退原图） */
    public LoadedFile thumb(Long userId, Long fileId) {
        return scaled(userId, fileId, 480, "thumb_");
    }

    /** 读取预览图（1600px：放大查看用，避免直接拉取几十 MB 原图） */
    public LoadedFile preview(Long userId, Long fileId) {
        return scaled(userId, fileId, 1600, "preview_");
    }

    /** 按宽度生成缩放版 jpg 并缓存到磁盘；非图片或失败时回退原图内容 */
    private LoadedFile scaled(Long userId, Long fileId, int width, String prefix) {
        LoadedFileInfo lf = locate(userId, fileId);
        String contentType = lf.info().getContentType() == null ? "" : lf.info().getContentType();
        if (!contentType.startsWith("image/")) {
            return load(userId, fileId);
        }
        Path original = lf.path();
        Path scaled = original.resolveSibling(prefix + original.getFileName().toString().replaceAll("(?i)\\.(png|jpe?g|gif|webp|bmp)$", "") + ".jpg");
        try {
            if (!Files.exists(scaled)) {
                // 大图解码内存峰值高，串行生成避免并发 OOM；已缓存则直接读
                synchronized (this) {
                    if (!Files.exists(scaled)) {
                        net.coobird.thumbnailator.Thumbnails.of(original.toFile())
                                .width(width)
                                .outputQuality(0.8)
                                .outputFormat("jpg")
                                .toFile(scaled.toFile());
                    }
                }
            }
            return new LoadedFile(lf.info(), Files.readAllBytes(scaled));
        } catch (Exception e) {
            log.warn("生成缩放图失败 fileId={} width={}，回退原图: {}", fileId, width, e.getMessage());
            return load(userId, fileId);
        }
    }

    public record LoadedFile(FileInfo info, byte[] bytes) {
    }
}

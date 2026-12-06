package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.entity.FileInfo;
import com.ljw.life.service.FileService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/file")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping("/upload")
    public Result<Map<String, Object>> upload(@RequestAttribute("userId") Long userId,
                                              @RequestParam("file") MultipartFile file,
                                              @RequestParam("biz") String biz) {
        FileInfo f = fileService.upload(userId, biz, file);
        return Result.ok(Map.of(
                "id", f.getId(),
                "filename", f.getFilename(),
                "size", f.getSize(),
                "bizType", f.getBizType()
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> download(@RequestAttribute("userId") Long userId,
                                           @PathVariable Long id) {
        FileService.LoadedFile loaded = fileService.load(userId, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        loaded.info().getContentType() == null ? "application/octet-stream" : loaded.info().getContentType()))
                .body(loaded.bytes());
    }

    /** 缩略图（列表/详情网格用，480px jpg；点击放大仍走原图接口） */
    @GetMapping("/{id}/thumb")
    public ResponseEntity<byte[]> thumb(@RequestAttribute("userId") Long userId,
                                        @PathVariable Long id) {
        FileService.LoadedFile loaded = fileService.thumb(userId, id);
        boolean generated = loaded.info().getContentType() != null && loaded.info().getContentType().startsWith("image/");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(generated ? "image/jpeg"
                        : (loaded.info().getContentType() == null ? "application/octet-stream" : loaded.info().getContentType())))
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(365)).cachePublic())
                .body(loaded.bytes());
    }
}

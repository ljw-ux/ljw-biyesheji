package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.entity.FileInfo;
import com.ljw.life.service.FileService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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

import java.io.IOException;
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

    /** 原文件下载/播放：支持 HTTP Range（视频边下边播、拖动秒到），流式返回不再全量载入内存 */
    @GetMapping("/{id}")
    public ResponseEntity<?> download(@RequestAttribute("userId") Long userId,
                                      @PathVariable Long id,
                                      jakarta.servlet.http.HttpServletRequest request,
                                      jakarta.servlet.http.HttpServletResponse resp) throws IOException {
        FileService.LoadedFileInfo lf = fileService.locate(userId, id);
        MediaType mediaType = MediaType.parseMediaType(
                lf.info().getContentType() == null ? "application/octet-stream" : lf.info().getContentType());
        org.springframework.core.io.Resource resource;
        try {
            resource = new org.springframework.core.io.UrlResource(lf.path().toUri());
        } catch (Exception e) {
            throw new com.ljw.life.common.BizException("文件读取失败");
        }
        long contentLength;
        try {
            contentLength = resource.contentLength();
        } catch (IOException e) {
            throw new com.ljw.life.common.BizException("文件读取失败");
        }
        String range = request.getHeader("Range");
        if (range != null && range.startsWith("bytes=")) {
            java.util.List<org.springframework.http.HttpRange> ranges =
                    org.springframework.http.HttpRange.parseRanges(range);
            if (!ranges.isEmpty()) {
                org.springframework.http.HttpRange r = ranges.get(0);
                long start = r.getRangeStart(contentLength);
                long end = r.getRangeEnd(contentLength);
                long length = end - start + 1;
                // 直接手写响应流：绕开 ResourceRegion 消息转换器缺失问题（Spring Boot 不会自动注册该 converter）
                resp.setStatus(HttpStatus.PARTIAL_CONTENT.value());
                resp.setContentType(mediaType.toString());
                resp.setHeader(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + contentLength);
                resp.setHeader(HttpHeaders.ACCEPT_RANGES, "bytes");
                resp.setHeader(HttpHeaders.CACHE_CONTROL,
                        org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(365)).cachePublic()
                                .getHeaderValue());
                resp.setContentLengthLong(length);
                try (java.io.InputStream in = java.nio.file.Files.newInputStream(lf.path())) {
                    long skipped = 0;
                    while (skipped < start) {
                        long n = in.skip(start - skipped);
                        if (n <= 0) break;
                        skipped += n;
                    }
                    long copied = 0;
                    byte[] buf = new byte[64 * 1024];
                    while (copied < length) {
                        int n = in.read(buf, 0, (int) Math.min(buf.length, length - copied));
                        if (n < 0) break;
                        resp.getOutputStream().write(buf, 0, n);
                        copied += n;
                    }
                    resp.getOutputStream().flush();
                }
                return null;
            }
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(365)).cachePublic())
                .body(resource);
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

    /** 预览图（1600px：点击放大查看用，几百 KB 级别秒开） */
    @GetMapping("/{id}/preview")
    public ResponseEntity<byte[]> preview(@RequestAttribute("userId") Long userId,
                                          @PathVariable Long id) {
        FileService.LoadedFile loaded = fileService.preview(userId, id);
        boolean generated = loaded.info().getContentType() != null && loaded.info().getContentType().startsWith("image/");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(generated ? "image/jpeg"
                        : (loaded.info().getContentType() == null ? "application/octet-stream" : loaded.info().getContentType())))
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(365)).cachePublic())
                .body(loaded.bytes());
    }
}

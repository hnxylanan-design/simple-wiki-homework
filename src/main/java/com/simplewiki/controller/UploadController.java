package com.simplewiki.controller;

import com.simplewiki.auth.RequireRole;
import com.simplewiki.auth.UserRole;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.Result;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class UploadController {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "png", "image/png", "jpg", "image/jpeg", "jpeg", "image/jpeg",
            "gif", "image/gif", "webp", "image/webp");

    private final Path uploadDir;

    public UploadController(@Value("${wiki.upload-dir}") String uploadDir) {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @PostMapping("/api/uploads/image")
    @RequireRole(UserRole.EDITOR)
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > MAX_SIZE) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择不超过 5 MB 的非空图片");
        }
        String rawName = file.getOriginalFilename();
        String originalName = rawName == null ? "" : rawName.replaceAll("^.*[/\\\\]", "");
        int dot = originalName.lastIndexOf('.');
        String extension = dot < 0 ? "" : originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
        String mimeType = IMAGE_TYPES.get(extension);
        if (mimeType == null || !mimeType.equalsIgnoreCase(file.getContentType())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择 PNG、JPEG、GIF 或 WebP 图片");
        }

        String savedName = UUID.randomUUID() + "." + extension;
        Files.createDirectories(uploadDir);
        try (InputStream input = file.getInputStream()) {
            Files.copy(input, uploadDir.resolve(savedName));
        }
        return Result.success(Map.of("url", "/uploads/" + savedName, "name", originalName));
    }
}

package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.upload.UploadFile;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.upload.UploadFileMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatImageService {

    private static final int MAX_IMAGES = 4;
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private final UploadFileMapper uploadFileMapper;
    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public List<String> normalizeUrls(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String raw : urls) {
            if (raw == null) {
                continue;
            }
            String url = raw.trim();
            if (url.isEmpty()) {
                continue;
            }
            if (url.length() > 255 || !url.startsWith("/uploads/") || url.contains("..")) {
                throw new BizException(ErrorCode.BAD_REQUEST, "图片地址无效");
            }
            if (!result.contains(url)) {
                result.add(url);
            }
        }
        if (result.size() > MAX_IMAGES) {
            throw new BizException(ErrorCode.BAD_REQUEST, "最多上传 4 张图片");
        }
        return result;
    }

    public List<Media> load(Long userId, List<String> urls, boolean strict) {
        List<Media> media = new ArrayList<>();
        if (urls == null) {
            return media;
        }
        for (String url : urls) {
            UploadFile file = findOwned(userId, url);
            if (file == null) {
                if (strict) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "图片不存在或无权访问");
                }
                continue;
            }
            try {
                Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
                Path target = root.resolve(file.getStoredPath() == null ? "" : file.getStoredPath()).normalize();
                if (!target.startsWith(root) || !Files.isRegularFile(target)) {
                    throw new IllegalStateException("image file missing");
                }
                if (Files.size(target) > MAX_BYTES) {
                    throw new IllegalStateException("image too large");
                }
                byte[] bytes = Files.readAllBytes(target);
                media.add(Media.builder()
                        .mimeType(MimeTypeUtils.parseMimeType(file.getMime()))
                        .data(bytes)
                        .build());
            } catch (Exception e) {
                log.warn("chat image load failed: {}", e.getMessage());
                if (strict) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "图片读取失败");
                }
            }
        }
        return media;
    }

    public List<String> parseStoredUrls(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        String[] parsed = JsonUtil.parse(json, String[].class);
        return parsed == null ? List.of() : Arrays.asList(parsed);
    }

    private UploadFile findOwned(Long userId, String url) {
        if (userId == null || url == null || url.isBlank()) {
            return null;
        }
        return uploadFileMapper.selectOne(new LambdaQueryWrapper<UploadFile>()
                .eq(UploadFile::getUrl, url)
                .eq(UploadFile::getUserId, userId)
                .last("LIMIT 1"));
    }
}
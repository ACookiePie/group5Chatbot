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

    /** 历史图片加载结果；bytes 为本批次实际读入的字节数，供调用方扣减预算。 */
    public record LoadedImages(List<Media> media, long bytes) {
    }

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

    /**
     * 只校验 upload_file 归属与磁盘元数据（存在、路径合法、大小上限），不读取图片字节。
     */
    public void validate(Long userId, List<String> urls, boolean strict) {
        if (urls == null) {
            return;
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
                resolveReadable(file);
            } catch (Exception e) {
                log.warn("chat image validate failed: {}", e.getMessage());
                if (strict) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "图片读取失败");
                }
            }
        }
    }

    /**
     * 历史消息图片加载：先按元数据判断数量与总字节预算，超限的图片直接跳过（降级为纯文本），
     * 不会把超出预算的图片读入内存。
     */
    public LoadedImages loadWithin(Long userId, List<String> urls, int maxImages, long maxBytes) {
        List<Media> media = new ArrayList<>();
        if (urls == null || urls.isEmpty() || maxImages <= 0 || maxBytes <= 0) {
            return new LoadedImages(media, 0);
        }
        long usedBytes = 0;
        for (String url : urls) {
            if (media.size() >= maxImages) {
                break;
            }
            UploadFile file = findOwned(userId, url);
            if (file == null) {
                continue;
            }
            try {
                Path target = resolveReadable(file);
                long size = Files.size(target);
                if (size > maxBytes - usedBytes) {
                    log.warn("history image skipped, byte budget exceeded: {}", url);
                    continue;
                }
                byte[] bytes = Files.readAllBytes(target);
                usedBytes += bytes.length;
                media.add(Media.builder()
                        .mimeType(MimeTypeUtils.parseMimeType(file.getMime()))
                        .data(bytes)
                        .build());
            } catch (Exception e) {
                log.warn("history image load failed: {}", e.getMessage());
            }
        }
        return new LoadedImages(media, usedBytes);
    }

    public List<String> parseStoredUrls(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        String[] parsed = JsonUtil.parse(json, String[].class);
        return parsed == null ? List.of() : Arrays.asList(parsed);
    }

    private Path resolveReadable(UploadFile file) {
        try {
            Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path target = root.resolve(file.getStoredPath() == null ? "" : file.getStoredPath()).normalize();
            if (!target.startsWith(root) || !Files.isRegularFile(target)) {
                throw new IllegalStateException("image file missing");
            }
            if (Files.size(target) > MAX_BYTES) {
                throw new IllegalStateException("image too large");
            }
            return target;
        } catch (Exception e) {
            throw new IllegalStateException("image file unavailable: " + e.getMessage(), e);
        }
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

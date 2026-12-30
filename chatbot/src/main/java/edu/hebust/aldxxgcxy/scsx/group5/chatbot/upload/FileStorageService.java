package edu.hebust.aldxxgcxy.scsx.group5.chatbot.upload;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAGIC_BYTES = 12;
    private static final int MAX_ORIGINAL_NAME_LENGTH = 255;
    private static final Set<String> ALLOWED_EXT = Set.of("png", "jpg", "jpeg", "webp");

    private final UploadFileMapper uploadFileMapper;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public UploadFile storeImage(MultipartFile file, Long userId) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件不能为空");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BizException(ErrorCode.BAD_REQUEST, "图片不能超过 5MB");
        }
        String rawOriginal = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = rawOriginal.contains(".")
                ? rawOriginal.substring(rawOriginal.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅支持 png、jpg、jpeg、webp 图片");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件类型不是图片");
        }
        String detectedType = detectImageType(file);
        if (detectedType == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件内容不是有效的图片");
        }
        String normalizedExt = "jpeg".equals(ext) ? "jpg" : ext;
        if (!normalizedExt.equals(detectedType)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件内容与扩展名不一致");
        }
        String original = rawOriginal.length() > MAX_ORIGINAL_NAME_LENGTH
                ? rawOriginal.substring(0, MAX_ORIGINAL_NAME_LENGTH) : rawOriginal;
        String month = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String relative = month + "/" + UUID.randomUUID() + "." + ext;
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法文件路径");
        }
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target.toFile());
        } catch (IOException e) {
            deleteQuietly(target);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件保存失败");
        } catch (RuntimeException e) {
            deleteQuietly(target);
            throw e;
        }
        UploadFile row = new UploadFile();
        row.setUserId(userId);
        row.setOriginalName(original);
        row.setStoredPath(relative);
        row.setUrl("/uploads/" + relative);
        row.setMime(mimeFor(detectedType));
        row.setSizeBytes(file.getSize());
        row.setCreateTime(LocalDateTime.now());
        try {
            uploadFileMapper.insert(row);
        } catch (RuntimeException e) {
            deleteQuietly(target);
            throw e;
        }
        return row;
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("failed to clean orphan upload file {}: {}", path, e.getMessage());
        }
    }

    private static String detectImageType(MultipartFile file) {
        byte[] header = new byte[MAGIC_BYTES];
        int read;
        try (InputStream input = file.getInputStream()) {
            read = input.readNBytes(header, 0, MAGIC_BYTES);
        } catch (IOException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "无法读取图片内容");
        }
        if (read >= 8
                && (header[0] & 0xFF) == 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47
                && header[4] == 0x0D && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A) {
            return "png";
        }
        if (read >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (read >= 12 && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private static String mimeFor(String detectedType) {
        return switch (detectedType) {
            case "png" -> "image/png";
            case "jpg" -> "image/jpeg";
            case "webp" -> "image/webp";
            default -> "application/octet-stream";
        };
    }
}
package edu.hebust.aldxxgcxy.scsx.group5.chatbot.upload;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private final FileStorageService fileStorageService;

    @PostMapping("/image")
    public R<Map<String, Object>> uploadImage(@RequestParam("file") MultipartFile file, @CurrentUser LoginUser user) {
        if (file == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "缺少文件");
        }
        UploadFile row = fileStorageService.storeImage(file, user.userId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", row.getUrl());
        data.put("fileId", row.getId());
        return R.ok(data);
    }
}
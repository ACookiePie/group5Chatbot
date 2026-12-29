package edu.hebust.aldxxgcxy.scsx.group5.chatbot.upload;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("upload_file")
public class UploadFile {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String originalName;
    private String storedPath;
    private String url;
    private String mime;
    private Long sizeBytes;
    private LocalDateTime createTime;
}
package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PlatformConfigService {

    private final PlatformConfigMapper mapper;

    public String get(String key) {
        PlatformConfig row = mapper.selectOne(new LambdaQueryWrapper<PlatformConfig>()
                .eq(PlatformConfig::getConfigKey, key));
        return row == null ? null : row.getConfigValue();
    }

    public String getOrDefault(String key, String defaultValue) {
        String value = get(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    public void set(String key, String value, Long updateBy) {
        PlatformConfig row = mapper.selectOne(new LambdaQueryWrapper<PlatformConfig>()
                .eq(PlatformConfig::getConfigKey, key));
        if (row == null) {
            PlatformConfig insert = new PlatformConfig();
            insert.setConfigKey(key);
            insert.setConfigValue(value);
            insert.setDescription("");
            insert.setUpdateBy(updateBy);
            insert.setUpdateTime(LocalDateTime.now());
            mapper.insert(insert);
        } else {
            row.setConfigValue(value);
            row.setUpdateBy(updateBy);
            row.setUpdateTime(LocalDateTime.now());
            mapper.updateById(row);
        }
    }

    public List<PlatformConfig> list() {
        return mapper.selectList(null);
    }
}
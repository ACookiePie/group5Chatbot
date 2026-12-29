package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.support;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MemberAiAccessGuard {

    private final UserMapper userMapper;

    public void requireAdmin(Long userId, String deniedMessage) {
        UserEntity user = userId == null ? null : userMapper.selectById(userId);
        if (user == null || !"admin".equalsIgnoreCase(user.getRole()) || user.getStatus() == null
                || user.getStatus() != 1) {
            throw new BizException(ErrorCode.FORBIDDEN, deniedMessage);
        }
    }
}

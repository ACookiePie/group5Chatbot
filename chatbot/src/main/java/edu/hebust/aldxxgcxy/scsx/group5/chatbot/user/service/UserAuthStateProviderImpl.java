package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.UserAuthState;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.UserAuthStateProvider;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserAuthStateProviderImpl implements UserAuthStateProvider {

    private final UserMapper userMapper;

    @Override
    public UserAuthState load(Long userId) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        return new UserAuthState(user.getStatus(), user.getPwdVersion(), user.getRole());
    }
}

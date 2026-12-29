package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

public interface UserAuthStateProvider {

    UserAuthState load(Long userId);
}
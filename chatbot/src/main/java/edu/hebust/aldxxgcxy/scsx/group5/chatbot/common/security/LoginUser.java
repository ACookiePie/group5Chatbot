package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

public record LoginUser(Long userId, String username, String role, Integer pwdVersion, String epoch) {
}
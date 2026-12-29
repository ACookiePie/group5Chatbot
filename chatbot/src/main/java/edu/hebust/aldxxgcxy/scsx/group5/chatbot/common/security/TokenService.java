package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

public interface TokenService {

    LoginUser parse(String token);
}
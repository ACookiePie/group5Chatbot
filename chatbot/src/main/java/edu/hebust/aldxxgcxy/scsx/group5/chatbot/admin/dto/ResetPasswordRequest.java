package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

/**
 * 管理员重置密码请求：password 留空时自动生成临时密码并只在响应中返回一次。
 */
public record ResetPasswordRequest(String password) {
}

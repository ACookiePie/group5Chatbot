package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error;

import lombok.Getter;

@Getter
public enum ErrorCode {

    SUCCESS(0, 200, "ok"),
    BAD_REQUEST(40001, 400, "参数校验失败"),
    UNAUTHORIZED(40100, 401, "未登录或 token 无效"),
    TOKEN_EXPIRED(40101, 401, "token 已过期或服务已重启"),
    TOKEN_INVALID(40102, 401, "账号已禁用或密码已变更"),
    FORBIDDEN(40300, 403, "无权限"),
    ACCESS_DENIED(40301, 403, "越权访问"),
    NOT_FOUND(40400, 404, "资源不存在"),
    METHOD_NOT_ALLOWED(40500, 405, "请求方法不支持"),
    CONFLICT(40900, 409, "数据已存在"),
    STATE_ERROR(40901, 409, "状态流转非法"),
    RATE_LIMITED(42900, 429, "请求过于频繁，请稍后再试"),
    INTERNAL_ERROR(50000, 500, "服务器内部错误"),
    LLM_ERROR(50200, 502, "模型调用失败"),
    LLM_TIMEOUT(50201, 504, "模型调用超时，请重试"),
    LLM_NOT_CONFIGURED(50300, 503, "模型未配置"),
    ACTION_NOT_FOUND(60001, 404, "待确认操作不存在或已过期"),
    ACTION_PROCESSED(60002, 409, "待确认操作已处理");

    private final int code;
    private final int httpStatus;
    private final String message;

    ErrorCode(int code, int httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}

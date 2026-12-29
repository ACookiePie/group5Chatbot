package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    INVALID_REQUEST(40001, "请求参数不正确", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(40100, "未登录或登录已过期", HttpStatus.UNAUTHORIZED),
    INVALID_CREDENTIALS(40101, "用户名或密码错误", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(40300, "无权执行该操作", HttpStatus.FORBIDDEN),
    ACCOUNT_DISABLED(40301, "账户已停用，请联系管理员", HttpStatus.FORBIDDEN),
    NOT_FOUND(40400, "接口不存在", HttpStatus.NOT_FOUND),
    USER_NOT_FOUND(40401, "用户不存在", HttpStatus.NOT_FOUND),
    MEMBER_NOT_FOUND(40402, "会员档案不存在", HttpStatus.NOT_FOUND),
    METHOD_NOT_ALLOWED(40500, "请求方法不支持", HttpStatus.METHOD_NOT_ALLOWED),
    USERNAME_EXISTS(40901, "用户名已被使用", HttpStatus.CONFLICT),
    MEMBER_ALREADY_EXISTS(40902, "该用户已建立会员档案", HttpStatus.CONFLICT),
    DATA_CONFLICT(40900, "数据冲突，请稍后重试", HttpStatus.CONFLICT),
    OLD_PASSWORD_INCORRECT(40002, "原密码不正确", HttpStatus.BAD_REQUEST),
    PASSWORD_REUSE(40003, "新密码不能与原密码相同", HttpStatus.BAD_REQUEST),
    INTERNAL_ERROR(50000, "服务暂时不可用，请稍后重试", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int code() {
        return code;
    }

    public String message() {
        return message;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }
}

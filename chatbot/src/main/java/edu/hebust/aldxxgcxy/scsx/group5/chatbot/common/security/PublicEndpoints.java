package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

public final class PublicEndpoints {

    public static final String LOGIN = "/api/auth/login";
    public static final String REGISTER = "/api/auth/register";
    public static final String HEALTH = "/api/health";

    private PublicEndpoints() {
    }

    public static boolean isPublicRequestPath(String path) {
        return LOGIN.equals(path)
                || REGISTER.equals(path)
                || HEALTH.equals(path)
                || "/error".equals(path)
                || path.startsWith("/uploads/");
    }
}

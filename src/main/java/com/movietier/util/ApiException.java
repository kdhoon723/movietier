//20241476-김도훈-(2026-12-05)
package com.movietier.util;

/**
 * API 오류. HTTP 상태 코드와 오류 코드, 화면에 보여줄 한국어 메시지를 담는다.
 * ApiServlet이 잡아서 {"error":{"code","message"}} 형식으로 응답한다.
 */
public class ApiException extends RuntimeException {

    private final int status;
    private final String code;

    public ApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(400, "INVALID_INPUT", message);
    }

    public static ApiException loginRequired() {
        return new ApiException(401, "LOGIN_REQUIRED", "로그인이 필요해요");
    }

    public static ApiException forbidden() {
        return new ApiException(403, "FORBIDDEN", "권한이 없어요");
    }

    public static ApiException notFound(String code, String message) {
        return new ApiException(404, code, message);
    }
}

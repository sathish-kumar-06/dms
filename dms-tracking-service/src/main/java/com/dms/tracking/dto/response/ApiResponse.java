package com.dms.tracking.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {
    private boolean success;
    private T data;
    private String message;
    private LocalDateTime timestamp;
    private ErrorDetail error;

    public static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.<T>builder().success(true).data(data).timestamp(LocalDateTime.now()).build();
    }
    public static <T> ApiResponse<T> message(String msg) {
        return ApiResponse.<T>builder().success(true).message(msg).timestamp(LocalDateTime.now()).build();
    }
    public static <T> ApiResponse<T> error(String code, String msg) {
        return ApiResponse.<T>builder().success(false)
                .error(new ErrorDetail(code, msg, null)).timestamp(LocalDateTime.now()).build();
    }

    @Data @AllArgsConstructor @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ErrorDetail {
        private String code;
        private String message;
        private List<FieldError> details;
    }
    @Data @AllArgsConstructor
    public static class FieldError { private String field; private String message; }
}

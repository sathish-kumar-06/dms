package com.dms.order.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import org.springframework.data.domain.Page;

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
    private PaginationMeta pagination;

    public static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.<T>builder().success(true).data(data).timestamp(LocalDateTime.now()).build();
    }
    public static <T> ApiResponse<T> ok(T data, String message) {
        return ApiResponse.<T>builder().success(true).data(data).message(message).timestamp(LocalDateTime.now()).build();
    }
    public static <T> ApiResponse<List<T>> ok(Page<T> page) {
        return ApiResponse.<List<T>>builder().success(true).data(page.getContent())
                .pagination(PaginationMeta.of(page)).timestamp(LocalDateTime.now()).build();
    }
    public static <T> ApiResponse<T> created(T data, String message) {
        return ApiResponse.<T>builder().success(true).data(data).message(message).timestamp(LocalDateTime.now()).build();
    }
    public static <T> ApiResponse<T> message(String msg) {
        return ApiResponse.<T>builder().success(true).message(msg).timestamp(LocalDateTime.now()).build();
    }
    public static <T> ApiResponse<T> error(String code, String message) {
        return ApiResponse.<T>builder().success(false)
                .error(new ErrorDetail(code, message, null)).timestamp(LocalDateTime.now()).build();
    }

    @Data @AllArgsConstructor @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ErrorDetail {
        private String code;
        private String message;
        private List<FieldError> details;
    }

    @Data @AllArgsConstructor
    public static class FieldError {
        private String field;
        private String message;
    }

    @Data @Builder
    public static class PaginationMeta {
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;
        private boolean first;
        private boolean last;

        public static PaginationMeta of(Page<?> page) {
            return PaginationMeta.builder()
                    .page(page.getNumber()).size(page.getSize())
                    .totalElements(page.getTotalElements()).totalPages(page.getTotalPages())
                    .first(page.isFirst()).last(page.isLast()).build();
        }
    }
}

package com.haunc0716.fithire.speech.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SpeechApiResponse<T> {

    private boolean success;

    private T data;

    private String message;

    private String errorCode;

    public static <T> SpeechApiResponse<T> ok(T data, String message) {
        return SpeechApiResponse.<T>builder()
                .success(true)
                .data(data)
                .message(message)
                .errorCode(null)
                .build();
    }

    public static <T> SpeechApiResponse<T> error(String message, String errorCode) {
        return SpeechApiResponse.<T>builder()
                .success(false)
                .data(null)
                .message(message)
                .errorCode(errorCode)
                .build();
    }
}

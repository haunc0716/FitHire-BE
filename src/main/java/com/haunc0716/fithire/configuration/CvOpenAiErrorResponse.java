package com.haunc0716.fithire.configuration;

import lombok.Data;

@Data
public class CvOpenAiErrorResponse {
    private CvOpenAiError error;

    @Data
    public static class CvOpenAiError {
        private String message;
        private String type;
        private String code;
    }
}

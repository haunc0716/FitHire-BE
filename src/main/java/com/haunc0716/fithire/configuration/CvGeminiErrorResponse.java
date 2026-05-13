package com.haunc0716.fithire.configuration;

import lombok.Data;

@Data
public class CvGeminiErrorResponse {
    private int code;
    private String message;
    private String status;
}

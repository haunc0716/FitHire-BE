package com.haunc0716.fithire.speech.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class SpeechException extends RuntimeException {

    private final HttpStatus status;

    private final SpeechErrorCode errorCode;

    public SpeechException(HttpStatus status, SpeechErrorCode errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }
}

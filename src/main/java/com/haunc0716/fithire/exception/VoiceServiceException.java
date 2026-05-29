package com.haunc0716.fithire.exception;

import org.springframework.http.HttpStatus;

public class VoiceServiceException extends ApiException {

    private final VoiceErrorCode code;

    public VoiceServiceException(
            HttpStatus status,
            VoiceErrorCode code,
            String message
    ) {
        super(status, message);
        this.code = code;
    }

    public VoiceErrorCode getCode() {
        return code;
    }
}

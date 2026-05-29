package com.haunc0716.fithire.speech.exception;

public enum SpeechErrorCode {
    STT_REQUEST_INVALID,
    STT_UNSUPPORTED_FORMAT,
    STT_AUDIO_TOO_SHORT,
    STT_AUDIO_TOO_LARGE,
    STT_TIMEOUT,
    STT_EMPTY_TRANSCRIPT,
    STT_PROVIDER_ERROR,
    STT_CONFIG_INVALID
}

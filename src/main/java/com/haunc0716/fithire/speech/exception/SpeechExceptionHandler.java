package com.haunc0716.fithire.speech.exception;

import com.haunc0716.fithire.speech.controller.TranscriptionController;
import com.haunc0716.fithire.speech.dto.SpeechApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@Slf4j
@RestControllerAdvice(assignableTypes = TranscriptionController.class)
public class SpeechExceptionHandler {

    @ExceptionHandler(SpeechException.class)
    public ResponseEntity<SpeechApiResponse<Void>> handleSpeechException(SpeechException ex) {
        return ResponseEntity
                .status(ex.getStatus())
                .body(SpeechApiResponse.error(ex.getMessage(), ex.getErrorCode().name()));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MethodArgumentNotValidException.class})
    public ResponseEntity<SpeechApiResponse<Void>> handleBadRequest(Exception ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(SpeechApiResponse.error("Yêu cầu không hợp lệ.", SpeechErrorCode.STT_REQUEST_INVALID.name()));
    }

    @ExceptionHandler({
            MissingServletRequestPartException.class,
            MissingServletRequestParameterException.class,
            MultipartException.class
    })
    public ResponseEntity<SpeechApiResponse<Void>> handleMultipartRequestError(Exception ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(SpeechApiResponse.error(
                        "File audio chưa hợp lệ hoặc thiếu tham số bắt buộc.",
                        SpeechErrorCode.STT_REQUEST_INVALID.name()
                ));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<SpeechApiResponse<Void>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(SpeechApiResponse.error(
                        "File audio vượt quá dung lượng tối đa.",
                        SpeechErrorCode.STT_AUDIO_TOO_LARGE.name()
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<SpeechApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("Unexpected speech error", ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(SpeechApiResponse.error("Không thể xử lý giọng nói hiện tại.", SpeechErrorCode.STT_PROVIDER_ERROR.name()));
    }
}

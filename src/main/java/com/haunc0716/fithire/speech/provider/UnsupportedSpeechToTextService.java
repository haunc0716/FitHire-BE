package com.haunc0716.fithire.speech.provider;

import com.haunc0716.fithire.configuration.SpeechToTextProperties;
import com.haunc0716.fithire.speech.dto.TranscriptionResult;
import com.haunc0716.fithire.speech.exception.SpeechErrorCode;
import com.haunc0716.fithire.speech.exception.SpeechException;
import com.haunc0716.fithire.speech.service.SpeechToTextService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@ConditionalOnMissingBean(SpeechToTextService.class)
public class UnsupportedSpeechToTextService implements SpeechToTextService {

    private final SpeechToTextProperties speechToTextProperties;

    @Override
    public TranscriptionResult transcribe(MultipartFile audioFile) {
        throw new SpeechException(
                HttpStatus.BAD_REQUEST,
                SpeechErrorCode.STT_CONFIG_INVALID,
                "Provider STT '" + speechToTextProperties.getProvider() + "' chưa được hỗ trợ."
        );
    }
}

package com.haunc0716.fithire.service;

import com.haunc0716.fithire.service.mockinterview.model.VoiceTranscriptionResult;
import org.springframework.web.multipart.MultipartFile;

public interface SpeechToTextService {

    VoiceTranscriptionResult transcribe(
            MultipartFile file
    );
}

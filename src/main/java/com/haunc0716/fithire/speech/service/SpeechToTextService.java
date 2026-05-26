package com.haunc0716.fithire.speech.service;

import com.haunc0716.fithire.speech.dto.TranscriptionResult;
import org.springframework.web.multipart.MultipartFile;

public interface SpeechToTextService {

    TranscriptionResult transcribe(MultipartFile audioFile);
}

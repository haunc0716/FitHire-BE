package com.haunc0716.fithire.service;

import com.haunc0716.fithire.service.mockinterview.model.StoredAudioFile;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface MockInterviewAudioStorageService {

    StoredAudioFile saveAnswerAudio(
            Long userId,
            UUID sessionId,
            UUID questionId,
            MultipartFile file
    );

    byte[] readByStorageKey(
            String storageKey
    );
}

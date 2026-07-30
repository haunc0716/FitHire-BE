package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.cvscoring.*;
import org.springframework.data.domain.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface CvScoringService {

    CvScoringResponse scoreCv(
            Long userId,
            MultipartFile file,
            String jobDescription
    );

    Page<CvScoringHistoryItemResponse>
    getHistory(
            Long userId,
            Pageable pageable
    );

    CvScoringResponse getDetail(
            Long userId,
            UUID sessionId
    );
}

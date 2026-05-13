package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.cvscoring.*;
import org.springframework.data.domain.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface CvScoringService {

    CvScoringResponse scoreCv(
            MultipartFile file
    );

    Page<CvScoringHistoryItemResponse>
    getHistory(
            Pageable pageable
    );

    CvScoringResponse getDetail(
            UUID sessionId
    );
}
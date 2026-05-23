package com.haunc0716.fithire.service;

import org.springframework.web.multipart.MultipartFile;

public interface CvTextExtractorService {

    String extractText(
            MultipartFile file
    );
}
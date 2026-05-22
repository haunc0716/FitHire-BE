package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.service.CvTextExtractorService;
import lombok.SneakyThrows;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class CvTextExtractorServiceImpl
        implements CvTextExtractorService {

    @Override
    @SneakyThrows
    public String extractText(
            MultipartFile file
    ) {

        PDDocument document =
                PDDocument.load(
                        file.getInputStream()
                );

        PDFTextStripper stripper =
                new PDFTextStripper();

        String text =
                stripper.getText(document);

        document.close();

        return text;
    }
}
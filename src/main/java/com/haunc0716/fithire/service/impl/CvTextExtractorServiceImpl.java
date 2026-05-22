package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.service.CvTextExtractorService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
public class CvTextExtractorServiceImpl
        implements CvTextExtractorService {

    @Override
    public String extractText(
            MultipartFile file
    ) {

        try (PDDocument document =
                     PDDocument.load(
                             file.getInputStream()
                     )) {
            if (document.getNumberOfPages() == 0) {
                throw new RuntimeException(
                        "PDF has no pages"
                );
            }

            PDFTextStripper stripper =
                    new PDFTextStripper();

            String text =
                    stripper.getText(document)
                            .trim();

            if (text.isBlank()) {
                throw new RuntimeException(
                        "Cannot extract text from PDF. The file may be image-based (scanned)."
                );
            }

            return text;
        } catch (IOException ex) {
            throw new RuntimeException(
                    "Invalid PDF file",
                    ex
            );
        }
    }
}

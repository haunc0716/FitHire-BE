package com.haunc0716.fithire.util;

import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;

public class FileValidatorUtil {

    private static final long
            MAX_FILE_SIZE =
            5 * 1024 * 1024;

    private static final Set<String>
            ALLOWED_TYPES =
            Set.of(
                    "application/pdf",
                    "application/x-pdf",
                    "application/acrobat",
                    "application/octet-stream"
            );

    public static void validate(
            MultipartFile file
    ) {

        if (file.isEmpty()) {

            throw new RuntimeException(
                    "File is empty"
            );
        }

        if (file.getSize() >
                MAX_FILE_SIZE) {

            throw new RuntimeException(
                    "File exceeds 5MB"
            );
        }

        String fileName =
                file.getOriginalFilename();

        if (fileName == null ||
                !fileName.toLowerCase(Locale.ROOT)
                        .endsWith(".pdf")) {

            throw new RuntimeException(
                    "Only PDF files are supported"
            );
        }

        String contentType =
                file.getContentType();

        if (contentType != null &&
                !contentType.isBlank()) {

            String normalizedType =
                    contentType
                            .split(";", 2)[0]
                            .trim()
                            .toLowerCase(Locale.ROOT);

            if (!ALLOWED_TYPES.contains(
                    normalizedType
            )) {

                throw new RuntimeException(
                        "Unsupported file type. Please upload a PDF file."
                );
            }
        }
    }
}

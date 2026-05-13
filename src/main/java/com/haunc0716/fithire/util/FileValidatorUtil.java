package com.haunc0716.fithire.util;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public class FileValidatorUtil {

    private static final long
            MAX_FILE_SIZE =
            5 * 1024 * 1024;

    private static final List<String>
            ALLOWED_TYPES =
            List.of(
                    "application/pdf",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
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

        if (!ALLOWED_TYPES.contains(
                file.getContentType()
        )) {

            throw new RuntimeException(
                    "Unsupported file type"
            );
        }
    }
}
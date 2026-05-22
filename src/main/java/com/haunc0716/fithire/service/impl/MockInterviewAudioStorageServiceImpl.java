package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.configuration.InterviewVoiceProperties;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.MockInterviewAudioStorageService;
import com.haunc0716.fithire.service.mockinterview.model.StoredAudioFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MockInterviewAudioStorageServiceImpl
        implements MockInterviewAudioStorageService {

    private static final DateTimeFormatter FILE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final Path rootDirectory;

    public MockInterviewAudioStorageServiceImpl(
            InterviewVoiceProperties interviewVoiceProperties
    ) {
        this.rootDirectory = Paths.get(
                interviewVoiceProperties.getStorageRootDir()
        ).toAbsolutePath().normalize();
    }

    @Override
    public StoredAudioFile saveAnswerAudio(
            Long userId,
            UUID sessionId,
            UUID questionId,
            MultipartFile file
    ) {

        if (file == null || file.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "File audio là bắt buộc."
            );
        }

        String extension = detectExtension(file);
        String fileName = FILE_TIME_FORMATTER.format(LocalDateTime.now())
                + "_"
                + UUID.randomUUID().toString().substring(0, 8)
                + "."
                + extension;

        Path folderPath = rootDirectory
                .resolve("user-" + userId)
                .resolve("session-" + sessionId)
                .resolve("question-" + questionId)
                .normalize();

        verifyInsideRoot(folderPath);

        try {
            Files.createDirectories(folderPath);
            Path filePath = folderPath.resolve(fileName).normalize();
            verifyInsideRoot(filePath);
            Files.write(filePath, file.getBytes());

            String storageKey = normalizeKey(
                    rootDirectory.relativize(filePath)
                            .toString()
            );

            return new StoredAudioFile(
                    storageKey,
                    null,
                    file.getContentType(),
                    file.getOriginalFilename(),
                    file.getSize()
            );
        } catch (IOException ex) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Không thể lưu file audio: " + ex.getMessage()
            );
        }
    }

    @Override
    public byte[] readByStorageKey(
            String storageKey
    ) {

        if (storageKey == null || storageKey.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Audio storage key là bắt buộc."
            );
        }

        Path filePath = rootDirectory
                .resolve(storageKey)
                .normalize();

        verifyInsideRoot(filePath);

        if (!Files.exists(filePath)) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "Không tìm thấy file audio."
            );
        }

        try {
            return Files.readAllBytes(filePath);
        } catch (IOException ex) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Không thể đọc file audio: " + ex.getMessage()
            );
        }
    }

    private String detectExtension(
            MultipartFile file
    ) {

        String originalFileName = file.getOriginalFilename();
        if (originalFileName != null) {
            int dotIndex = originalFileName.lastIndexOf('.');
            if (dotIndex > -1 && dotIndex < originalFileName.length() - 1) {
                return sanitizeExtension(
                        originalFileName.substring(dotIndex + 1)
                );
            }
        }

        String contentType = file.getContentType();
        if (contentType == null) {
            return "bin";
        }

        return switch (contentType.toLowerCase(Locale.ROOT)) {
            case "audio/mpeg" -> "mp3";
            case "audio/webm" -> "webm";
            case "audio/wav", "audio/x-wav" -> "wav";
            case "audio/mp4" -> "mp4";
            case "audio/ogg" -> "ogg";
            default -> "bin";
        };
    }

    private String sanitizeExtension(
            String extension
    ) {

        String normalized = extension
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");

        if (normalized.isBlank()) {
            return "bin";
        }

        return normalized;
    }

    private void verifyInsideRoot(
            Path path
    ) {

        Path normalizedRoot = rootDirectory.toAbsolutePath().normalize();
        Path normalizedPath = path.toAbsolutePath().normalize();

        if (!normalizedPath.startsWith(normalizedRoot)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Đường dẫn file không hợp lệ."
            );
        }
    }

    private String normalizeKey(
            String key
    ) {
        return key.replace('\\', '/');
    }
}

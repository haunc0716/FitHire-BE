package com.haunc0716.fithire.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.haunc0716.fithire.configuration.CvGeminiErrorResponse;
import com.haunc0716.fithire.configuration.CvGeminiProperties;
import com.haunc0716.fithire.configuration.CvGeminiResponse;
import com.haunc0716.fithire.dto.cv.request.CvParseRequest;
import com.haunc0716.fithire.dto.cv.response.CvDetailResponse;
import com.haunc0716.fithire.dto.cv.response.CvParseResponse;
import com.haunc0716.fithire.entity.Cv;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.CvStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.CvRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class CvParseServiceImpl implements CvParseService {

    private static final String CV_PARSER_PROMPT = """
            You are an advanced ATS CV Parser AI.
            Your task is to analyze a CV file and convert the CV into structured JSON data.
            Instructions:
            * Extract all possible candidate information
            * Return ONLY valid JSON
            * Do NOT explain anything
            * Do NOT use markdown
            * Do NOT wrap the response inside ```json
            * If a field is missing, return null or empty array
            * Do NOT invent information
            * Normalize all skills to lowercase
            * Remove duplicate skills
            * Keep original language from the CV
            * Dates should use YYYY-MM format if possible
            * You MUST infer the best-fit targetObject for this CV
            * targetObject should describe the career goal or role the candidate is applying for
            Required JSON structure:
            {
            "fullName": "",
            "email": "",
            "phone": "",
            "address": "",
            "summary": "",
            "targetObject": "",
            "linkedinUrl": "",
            "githubUrl": "",
            "portfolioUrl": "",
            "skills": [],
            "languages": [],
            "educations": [
            {
            "school": "",
            "major": "",
            "degree": "",
            "startDate": "",
            "endDate": "",
            "gpa": ""
            }
            ],
            "experiences": [
            {
            "company": "",
            "position": "",
            "startDate": "",
            "endDate": "",
            "description": "",
            "technologies": []
            }
            ],
            "projects": [
            {
            "name": "",
            "role": "",
            "description": "",
            "technologies": []
            }
            ],
            "certifications": [],
            "achievements": []
            }
            """;

    private final CvRepository cvRepository;
    private final UserService userService;
    private final CvGeminiProperties cvGeminiProperties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public CvParseResponse parseAndSave(Long userId, CvParseRequest request) {
        User user = userService.getActiveUserOrThrow(userId);

        Cv cv = cvRepository.save(Cv.builder()
                .user(user)
                .sourceUrl(request.urlCv())
                .status(CvStatus.PROCESSING)
                .build());

        try {
            byte[] pdfBytes = downloadPdf(request.urlCv());
            String cvText = extractText(pdfBytes);
            if (cvText.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "CV content is empty.");
            }

            String aiResponseJson = callGemini(cvText);
            CvParseResponse response = parseCvResponse(aiResponseJson);
            normalizeResponse(response);
            response.setTargetObject(resolveTargetObject(response, request.urlCv()));

            cv.setTargetObject(response.getTargetObject());
            cv.setAiResultJson(objectMapper.writeValueAsString(response));
            cv.setStatus(CvStatus.COMPLETED);
            cv.setParsedAt(java.time.Instant.now());
            cvRepository.save(cv);
            return response;
        } catch (ApiException ex) {
            markFailed(cv, ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            markFailed(cv, ex.getMessage());
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể parse CV.");
        }
    }

    private byte[] downloadPdf(String url) {
        try {
            ResponseEntity<byte[]> response = restTemplate.exchange(
                    URI.create(url),
                    HttpMethod.GET,
                    new HttpEntity<>(buildPdfHeaders()),
                    byte[].class
            );

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null || response.getBody().length == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Không tải được file PDF.");
            }
            return response.getBody();
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Không thể tải PDF từ URL.");
        }
    }

    private HttpHeaders buildPdfHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_PDF, MediaType.APPLICATION_OCTET_STREAM, MediaType.ALL));
        return headers;
    }

    private String extractText(byte[] pdfBytes) throws IOException {
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(pdfBytes))) {
            if (document.getNumberOfPages() == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PDF không có nội dung.");
            }

            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document).trim();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "File PDF không hợp lệ.");
        }
    }

    private String callGemini(String cvText) {
        if (cvGeminiProperties.getApiKey() == null || cvGeminiProperties.getApiKey().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Thiếu cấu hình Gemini API key.");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        String userPrompt = "Analyze this CV content and return JSON only:\n\n" + cvText;
        GeminiGenerateContentRequest payload = new GeminiGenerateContentRequest(List.of(
                new GeminiContent("system", List.of(new GeminiPart(CV_PARSER_PROMPT))),
                new GeminiContent("user", List.of(new GeminiPart(userPrompt)))
        ), new GeminiGenerationConfig(cvGeminiProperties.getTemperature(), cvGeminiProperties.getMaxTokens(), "application/json"));

        String endpoint = cvGeminiProperties.getEndpoint() + "/" + cvGeminiProperties.getModel() + ":generateContent?key=" + cvGeminiProperties.getApiKey();

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    endpoint,
                    HttpMethod.POST,
                    new HttpEntity<>(payload, headers),
                    String.class
            );

            String rawBody = response.getBody();
            if (rawBody == null || rawBody.isBlank()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Gemini response is empty.");
            }

            logGeminiResponse("success", response.getStatusCode().value(), rawBody);
            if (!response.getStatusCode().is2xxSuccessful()) {
                throw mapGeminiHttpError(response.getStatusCode(), rawBody);
            }

            CvGeminiResponse body = objectMapper.readValue(rawBody, CvGeminiResponse.class);
            if (body.getError() != null && body.getError().getMessage() != null) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, buildGeminiErrorMessage(
                        body.getError().getMessage(),
                        body.getError().getStatus(),
                        String.valueOf(body.getError().getCode())
                ));
            }
            if (body.getCandidates() == null || body.getCandidates().isEmpty()
                    || body.getCandidates().get(0).getContent() == null
                    || body.getCandidates().get(0).getContent().getParts() == null
                    || body.getCandidates().get(0).getContent().getParts().isEmpty()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Gemini returned no candidates.");
            }

            String text = body.getCandidates().get(0).getContent().getParts().get(0).getText();
            return sanitizeAiContent(text);
        } catch (org.springframework.web.client.HttpStatusCodeException ex) {
            String responseBody = ex.getResponseBodyAsString();
            logGeminiResponse("http-status-error", ex.getStatusCode().value(), responseBody);
            throw mapGeminiHttpError(ex.getStatusCode(), responseBody);
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Không thể gọi Gemini: " + extractRootMessage(ex));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Gemini returned invalid JSON: " + extractRootMessage(ex));
        }
    }

    private CvParseResponse parseCvResponse(String json) throws JsonProcessingException {
        return objectMapper.readValue(json, CvParseResponse.class);
    }

    private void normalizeResponse(CvParseResponse response) {
        response.setSkills(normalizeStringList(response.getSkills(), true));
        response.setLanguages(normalizeStringList(response.getLanguages(), false));
        response.setCertifications(normalizeStringList(response.getCertifications(), false));
        response.setAchievements(normalizeStringList(response.getAchievements(), false));
        if (response.getEducations() == null) {
            response.setEducations(new ArrayList<>());
        }
        if (response.getExperiences() == null) {
            response.setExperiences(new ArrayList<>());
        }
        if (response.getProjects() == null) {
            response.setProjects(new ArrayList<>());
        }
    }

    private List<String> normalizeStringList(List<String> values, boolean lowerCase) {
        if (values == null || values.isEmpty()) {
            return new ArrayList<>();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String value : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String normalized = value.trim();
            unique.add(lowerCase ? normalized.toLowerCase(Locale.ROOT) : normalized);
        }
        return new ArrayList<>(unique);
    }

    private String sanitizeAiContent(String content) {
        if (content == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Gemini returned empty content.");
        }
        String sanitized = content.trim();
        if (sanitized.startsWith("```")) {
            sanitized = sanitized.replaceFirst("^```(?:json)?\\s*", "");
            sanitized = sanitized.replaceFirst("\\s*```$", "");
        }
        return sanitized.trim();
    }

    private String resolveTargetObject(CvParseResponse response, String sourceUrl) {
        if (response.getTargetObject() != null && !response.getTargetObject().isBlank()) {
            return response.getTargetObject().trim();
        }
        if (response.getSummary() != null && !response.getSummary().isBlank()) {
            return response.getSummary().trim();
        }
        return sourceUrl;
    }

    private void logGeminiResponse(String phase, int statusCode, String body) {
        String snippet = body == null ? "" : body.substring(0, Math.min(body.length(), 2000));
        System.err.println("[CV-GEMINI] phase=" + phase + ", statusCode=" + statusCode + ", body=" + snippet);
    }

    private ApiException mapGeminiHttpError(org.springframework.http.HttpStatusCode statusCode, String responseBody) {
        String message = extractGeminiMessage(responseBody);
        if (statusCode.value() == 401 || statusCode.value() == 403) {
            return new ApiException(HttpStatus.BAD_GATEWAY, "Gemini auth failed: " + message);
        }
        if (statusCode.value() == 429) {
            return new ApiException(HttpStatus.BAD_GATEWAY, "Gemini rate limited: " + message);
        }
        if (statusCode.is5xxServerError()) {
            return new ApiException(HttpStatus.BAD_GATEWAY, "Gemini server error: " + message);
        }
        return new ApiException(HttpStatus.BAD_GATEWAY, "Gemini request failed: " + message);
    }

    private String extractGeminiMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "No response body.";
        }
        try {
            CvGeminiErrorResponse errorResponse = objectMapper.readValue(responseBody, CvGeminiErrorResponse.class);
            if (errorResponse.getMessage() != null) {
                return buildGeminiErrorMessage(
                        errorResponse.getMessage(),
                        errorResponse.getStatus(),
                        String.valueOf(errorResponse.getCode())
                );
            }
        } catch (Exception ignored) {
            // fall back to raw snippet below
        }
        return responseBody.substring(0, Math.min(responseBody.length(), 500));
    }

    private String buildGeminiErrorMessage(String message, String status, String code) {
        StringBuilder builder = new StringBuilder(message == null ? "Unknown Gemini error." : message);
        if (status != null && !status.isBlank()) {
            builder.append(" | status=").append(status);
        }
        if (code != null && !code.isBlank()) {
            builder.append(" | code=").append(code);
        }
        return builder.toString();
    }

    private String extractRootMessage(Exception ex) {
        Throwable root = ex;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage() == null ? ex.getMessage() : root.getMessage();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cv> getMyCvs(Long userId) {
        userService.getActiveUserOrThrow(userId);
        return cvRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public CvDetailResponse getMyCvDetail(Long userId, Long cvId) {
        userService.getActiveUserOrThrow(userId);
        Cv cv = cvRepository.findById(cvId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy CV."));
        if (!cv.getUser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem CV này.");
        }
        return CvDetailResponse.from(cv);
    }

    private void markFailed(Cv cv, String message) {
        cv.setStatus(CvStatus.FAILED);
        cv.setErrorMessage(Objects.requireNonNullElse(message, "Unknown error"));
        cvRepository.save(cv);
    }

    public record GeminiGenerateContentRequest(
            List<GeminiContent> contents,
            GeminiGenerationConfig generationConfig
    ) {
    }

    public record GeminiContent(String role, List<GeminiPart> parts) {
    }

    public record GeminiPart(String text) {
    }

    public record GeminiGenerationConfig(Double temperature, Integer maxOutputTokens, String responseMimeType) {
    }
}

package com.haunc0716.fithire.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.dto.cv.request.CvParseRequest;
import com.haunc0716.fithire.dto.cv.response.CvDetailResponse;
import com.haunc0716.fithire.dto.cv.response.CvParseResponse;
import com.haunc0716.fithire.entity.Cv;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.AiUseCase;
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
    private final CvAiClient cvAiClient;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public CvParseResponse parseAndSave(
            Long userId,
            CvParseRequest request
    ) {
        User user = userService.getActiveUserOrThrow(userId);

        Cv cv = cvRepository.save(
                Cv.builder()
                        .user(user)
                        .sourceUrl(request.urlCv())
                        .status(CvStatus.PROCESSING)
                        .build()
        );

        try {
            byte[] pdfBytes = downloadPdf(request.urlCv());
            String cvText = extractText(pdfBytes);
            if (cvText.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "CV content is empty.");
            }

            String prompt = buildParsePrompt(cvText);
            String aiResponseJson =
                    cvAiClient.generateJson(
                            prompt,
                            AiUseCase.CV_PARSE,
                            userId,
                            String.valueOf(cv.getId())
                    );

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
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot parse CV.");
        }
    }

    private byte[] downloadPdf(
            String url
    ) {
        try {
            ResponseEntity<byte[]> response = restTemplate.exchange(
                    URI.create(url),
                    HttpMethod.GET,
                    new HttpEntity<>(buildPdfHeaders()),
                    byte[].class
            );

            if (!response.getStatusCode().is2xxSuccessful() ||
                    response.getBody() == null ||
                    response.getBody().length == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot download PDF.");
            }
            return response.getBody();
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Cannot download PDF from URL.");
        }
    }

    private HttpHeaders buildPdfHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_PDF, MediaType.APPLICATION_OCTET_STREAM, MediaType.ALL));
        return headers;
    }

    private String extractText(
            byte[] pdfBytes
    ) throws IOException {
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(pdfBytes))) {
            if (document.getNumberOfPages() == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PDF has no content.");
            }

            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document).trim();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid PDF file.");
        }
    }

    private String buildParsePrompt(
            String cvText
    ) {
        return CV_PARSER_PROMPT + "\n\nCV CONTENT:\n" + cvText + "\n\nReturn JSON only.";
    }

    private CvParseResponse parseCvResponse(
            String json
    ) throws JsonProcessingException {
        return objectMapper.readValue(json, CvParseResponse.class);
    }

    private void normalizeResponse(
            CvParseResponse response
    ) {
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

    private List<String> normalizeStringList(
            List<String> values,
            boolean lowerCase
    ) {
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

    private String resolveTargetObject(
            CvParseResponse response,
            String sourceUrl
    ) {
        if (response.getTargetObject() != null && !response.getTargetObject().isBlank()) {
            return response.getTargetObject().trim();
        }
        if (response.getSummary() != null && !response.getSummary().isBlank()) {
            return response.getSummary().trim();
        }
        return sourceUrl;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cv> getMyCvs(
            Long userId
    ) {
        userService.getActiveUserOrThrow(userId);
        return cvRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public CvDetailResponse getMyCvDetail(
            Long userId,
            Long cvId
    ) {
        userService.getActiveUserOrThrow(userId);
        Cv cv = cvRepository.findById(cvId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CV not found."));
        if (!cv.getUser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not allowed to view this CV.");
        }
        return CvDetailResponse.from(cv);
    }

    private void markFailed(
            Cv cv,
            String message
    ) {
        cv.setStatus(CvStatus.FAILED);
        cv.setErrorMessage(Objects.requireNonNullElse(message, "Unknown error"));
        cvRepository.save(cv);
    }
}

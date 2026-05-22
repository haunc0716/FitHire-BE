package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.service.CvScoringAiService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class GeminiAiServiceImpl
        implements CvScoringAiService {

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.model}")
    private String model;

    private final RestTemplate
            restTemplate =
            new RestTemplate();

    @Override
    public String scoreCv(
            String cvText
    ) {

        String prompt =
                buildPrompt(cvText);

        String url =
                "https://generativelanguage.googleapis.com/v1beta/models/"
                        + model
                        + ":generateContent?key="
                        + apiKey;

        Map<String, Object> body =
                Map.of(
                        "contents",
                        new Object[]{
                                Map.of(
                                        "parts",
                                        new Object[]{
                                                Map.of(
                                                        "text",
                                                        prompt
                                                )
                                        }
                                )
                        }
                );

        HttpHeaders headers =
                new HttpHeaders();

        headers.setContentType(
                MediaType.APPLICATION_JSON
        );

        HttpEntity<Map<String, Object>>
                entity =
                new HttpEntity<>(
                        body,
                        headers
                );

        ResponseEntity<String> response =
                restTemplate.exchange(
                        url,
                        HttpMethod.POST,
                        entity,
                        String.class
                );

        return response.getBody();
    }

    private String buildPrompt(
            String cvText
    ) {

        return """
                You are an expert ATS evaluator and HR recruiter.

                Evaluate this CV carefully.

                Score each category from 0 to 100.

                Return ONLY valid JSON.

                {
                  "overallScore": 0,
                  "details": [],
                  "strengths": [],
                  "weaknesses": [],
                  "improvements": []
                }

                CV CONTENT:
                """ + cvText;
    }
}
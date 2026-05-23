package com.haunc0716.fithire.util;

import com.fasterxml.jackson.databind.*;
import lombok.SneakyThrows;

public class GeminiResponseParser {

    @SneakyThrows
    public static String extractText(
            String response
    ) {

        if (response == null ||
                response.isBlank()) {
            throw new RuntimeException(
                    "Gemini response is empty"
            );
        }

        ObjectMapper mapper =
                new ObjectMapper();

        JsonNode root =
                mapper.readTree(response);

        JsonNode candidates =
                root.path("candidates");

        if (!candidates.isArray() ||
                candidates.isEmpty()) {
            String errorMessage =
                    root.path("error")
                            .path("message")
                            .asText();

            throw new RuntimeException(
                    errorMessage.isBlank()
                            ? "Gemini returned no candidates"
                            : "Gemini error: " + errorMessage
            );
        }

        String text =
                candidates.get(0)
                        .path("content")
                        .path("parts")
                        .path(0)
                        .path("text")
                        .asText("")
                        .trim();

        if (text.isBlank()) {
            throw new RuntimeException(
                    "Gemini returned empty content"
            );
        }

        return text;
    }
}

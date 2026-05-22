package com.haunc0716.fithire.util;

import com.fasterxml.jackson.databind.*;
import lombok.SneakyThrows;

public class GeminiResponseParser {

    @SneakyThrows
    public static String extractText(
            String response
    ) {

        ObjectMapper mapper =
                new ObjectMapper();

        JsonNode root =
                mapper.readTree(response);

        return root
                .path("candidates")
                .get(0)
                .path("content")
                .path("parts")
                .get(0)
                .path("text")
                .asText();
    }
}
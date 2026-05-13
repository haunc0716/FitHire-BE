package com.haunc0716.fithire.configuration;

import java.util.List;
import lombok.Data;

@Data
public class CvGeminiResponse {
    private List<Candidate> candidates;
    private CvGeminiErrorResponse error;

    @Data
    public static class Candidate {
        private Content content;
    }

    @Data
    public static class Content {
        private List<Part> parts;
    }

    @Data
    public static class Part {
        private String text;
    }
}

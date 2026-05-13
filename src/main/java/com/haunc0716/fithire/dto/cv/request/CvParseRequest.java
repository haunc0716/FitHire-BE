package com.haunc0716.fithire.dto.cv.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CvParseRequest(
        @NotBlank(message = "urlCv is required.")
        @Pattern(regexp = "^https?://.+", message = "urlCv must be a valid http/https URL.")
        String urlCv
) {
}

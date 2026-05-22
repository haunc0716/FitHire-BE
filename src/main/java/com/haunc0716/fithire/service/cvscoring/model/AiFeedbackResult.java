package com.haunc0716.fithire.service.cvscoring.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiFeedbackResult {

    private List<String> strengths;

    private List<String> weaknesses;

    private List<String> suggestions;
}

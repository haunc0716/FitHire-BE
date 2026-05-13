package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.cvscoring.*;
import com.haunc0716.fithire.service.CvScoringService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/cv-scoring")
@RequiredArgsConstructor
public class CvScoringController {

    private final CvScoringService
            cvScoringService;

    @PostMapping(
            consumes =
                    MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<CvScoringResponse>
    scoreCv(
            @RequestParam("file")
            MultipartFile file
    ) {

        return ResponseEntity.ok(
                cvScoringService
                        .scoreCv(file)
        );
    }

    @GetMapping("/history")
    public ResponseEntity<
            Page<CvScoringHistoryItemResponse>
            > getHistory(
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                cvScoringService
                        .getHistory(pageable)
        );
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<CvScoringResponse>
    getDetail(
            @PathVariable UUID sessionId
    ) {

        return ResponseEntity.ok(
                cvScoringService
                        .getDetail(sessionId)
        );
    }
}
package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.cvscoring.*;
import com.haunc0716.fithire.service.CvScoringService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
            @AuthenticationPrincipal
            AuthUserPrincipal principal,
            @RequestParam("file")
            MultipartFile file
    ) {

        return ResponseEntity.ok(
                cvScoringService
                        .scoreCv(
                                principal.userId(),
                                file
                        )
        );
    }

    @GetMapping("/history")
    public ResponseEntity<
            Page<CvScoringHistoryItemResponse>
            > getHistory(
            @AuthenticationPrincipal
            AuthUserPrincipal principal,
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                cvScoringService
                        .getHistory(
                                principal.userId(),
                                pageable
                        )
        );
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<CvScoringResponse>
    getDetail(
            @AuthenticationPrincipal
            AuthUserPrincipal principal,
            @PathVariable UUID sessionId
    ) {

        return ResponseEntity.ok(
                cvScoringService
                        .getDetail(
                                principal.userId(),
                                sessionId
                        )
        );
    }
}

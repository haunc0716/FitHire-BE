package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.cv.request.CvParseRequest;
import com.haunc0716.fithire.dto.cv.response.CvDetailResponse;
import com.haunc0716.fithire.dto.cv.response.CvParseResponse;
import com.haunc0716.fithire.dto.cv.response.CvSummaryResponse;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.service.CvParseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cv")
@RequiredArgsConstructor
@Tag(name = "API CV", description = "Phân tích và lưu CV từ URL.")
public class CvController {

    private final CvParseService cvParseService;

    @PostMapping("/parse")
    @Operation(summary = "Parse CV từ URL", description = "Tải PDF CV từ URL, trích xuất nội dung, gọi AI và lưu kết quả vào DB.")
    public ResponseEntity<CvParseResponse> parse(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody CvParseRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }

        CvParseResponse response = cvParseService.parseAndSave(principal.userId(), request);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách CV của tôi", description = "Trả về tất cả CV mà người dùng hiện tại đã parse và lưu.")
    public ResponseEntity<List<CvSummaryResponse>> myCvs(@AuthenticationPrincipal AuthUserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }

        return ResponseEntity.ok(
                cvParseService.getMyCvs(principal.userId()).stream()
                        .map(CvSummaryResponse::from)
                        .toList()
        );
    }

    @GetMapping("/{id}")
    @Operation(summary = "Xem chi tiết CV", description = "Trả về chi tiết một CV của người dùng hiện tại.")
    public ResponseEntity<CvDetailResponse> cvDetail(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable Long id
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }

        return ResponseEntity.ok(cvParseService.getMyCvDetail(principal.userId(), id));
    }
}

package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.cvscoring.*;
import com.haunc0716.fithire.service.CvScoringService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(
        name = "API Chấm điểm CV",
        description = "Phân tích CV bằng AI, lưu lịch sử chấm điểm và xem chi tiết từng phiên chấm."
)
public class CvScoringController {

    private final CvScoringService
            cvScoringService;

    @PostMapping(
            value = {"", "/analyze"},
            consumes =
                    MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @Operation(
            summary = "Chấm điểm CV",
            description = "Tải lên file CV (PDF) để AI phân tích và trả về kết quả chấm điểm."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Chấm điểm CV thành công."),
            @ApiResponse(responseCode = "400", description = "File CV không hợp lệ hoặc dữ liệu đầu vào sai."),
            @ApiResponse(responseCode = "401", description = "Chưa xác thực người dùng."),
            @ApiResponse(responseCode = "403", description = "Vượt hạn mức sử dụng hoặc không có quyền dùng tính năng.")
    })
    public ResponseEntity<CvScoringResponse>
    scoreCv(
            @AuthenticationPrincipal
            AuthUserPrincipal principal,
            @RequestParam("file")
            MultipartFile file,
            @RequestParam(value = "jobDescription", required = false)
            String jobDescription
    ) {

        return ResponseEntity.ok(
                cvScoringService
                        .scoreCv(
                                principal.userId(),
                                file,
                                jobDescription
                        )
        );
    }

    @GetMapping("/history")
    @Operation(
            summary = "Lấy lịch sử chấm điểm CV",
            description = "Lấy danh sách lịch sử chấm điểm CV của người dùng hiện tại, có hỗ trợ phân trang."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Trả lịch sử chấm điểm thành công."),
            @ApiResponse(responseCode = "401", description = "Chưa xác thực người dùng.")
    })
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
    @Operation(
            summary = "Lấy chi tiết phiên chấm điểm CV",
            description = "Lấy thông tin chi tiết một phiên chấm điểm theo `sessionId`."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Trả chi tiết phiên chấm điểm thành công."),
            @ApiResponse(responseCode = "401", description = "Chưa xác thực người dùng."),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy phiên chấm điểm.")
    })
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

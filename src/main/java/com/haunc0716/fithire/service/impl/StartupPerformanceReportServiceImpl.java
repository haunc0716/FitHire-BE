package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.dto.admin.request.StartupPerformanceReportRequest;
import com.haunc0716.fithire.dto.admin.response.StartupPerformanceReportPreviewResponse;
import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.entity.UserExperienceSurvey;
import com.haunc0716.fithire.enums.PaymentStatus;
import com.haunc0716.fithire.enums.Role;
import com.haunc0716.fithire.enums.UserStatus;
import com.haunc0716.fithire.repository.AiRequestTokenUsageRepository;
import com.haunc0716.fithire.repository.PaymentRepository;
import com.haunc0716.fithire.repository.UserExperienceSurveyRepository;
import com.haunc0716.fithire.repository.UserRepository;
import com.haunc0716.fithire.service.PaymentService;
import com.haunc0716.fithire.service.StartupPerformanceReportService;
import com.haunc0716.fithire.service.report.StartupPerformanceReportData;
import com.haunc0716.fithire.service.report.StartupPerformanceReportData.SurveyRow;
import com.haunc0716.fithire.service.report.StartupPerformanceReportData.TransactionRow;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StartupPerformanceReportServiceImpl implements StartupPerformanceReportService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final Set<String> DEFAULT_SECTIONS = Set.of(
            "users",
            "revenue",
            "paidCustomers",
            "usage",
            "survey",
            "kpi",
            "transactions"
    );

    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final UserExperienceSurveyRepository surveyRepository;
    private final PaymentService paymentService;
    private final AiRequestTokenUsageRepository aiRequestTokenUsageRepository;

    @Override
    @Transactional(readOnly = true)
    public StartupPerformanceReportPreviewResponse preview(StartupPerformanceReportRequest request) {
        StartupPerformanceReportData data = buildData(request);
        return new StartupPerformanceReportPreviewResponse(
                data.fromDate(),
                data.toDate(),
                data.totalUsers(),
                data.verifiedUsers(),
                data.activeUsers(),
                data.paidCustomers(),
                data.freeUsers(),
                data.revenue(),
                data.successfulTransactions(),
                data.cvAnalyses(),
                data.mockInterviews(),
                data.surveyResponses(),
                data.averageSatisfaction(),
                data.recommendationRate(),
                achievement(data.totalUsers(), data.targetUsers()),
                achievement(data.revenue(), data.targetRevenue()),
                achievement(data.paidCustomers(), data.targetPaidCustomers()),
                achievement(data.cvAnalyses(), data.targetCvAnalyses()),
                achievement(data.mockInterviews(), data.targetMockInterviews())
        );
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generatePdf(StartupPerformanceReportRequest request) {
        StartupPerformanceReportData data = buildData(request);
        Set<String> sections = normalizeSections(request.sections());

        try (PDDocument document = new PDDocument()) {
            PdfWriter writer = new PdfWriter(document);
            writer.title("Báo cáo hiệu quả vận hành FitHire");
            writer.text("Kỳ báo cáo: " + data.fromDate().format(DATE_FORMAT) + " đến " + data.toDate().format(DATE_FORMAT));
            writer.spacer();

            writer.heading("Tóm tắt điều hành");
            writer.bullet("Tổng người dùng: " + data.totalUsers());
            writer.bullet("Khách hàng trả phí: " + data.paidCustomers());
            writer.bullet("Doanh thu: " + formatMoney(data.revenue()));
            writer.bullet("Lượt chấm CV: " + data.cvAnalyses());
            writer.bullet("Lượt phỏng vấn mô phỏng: " + data.mockInterviews());
            writer.bullet("Phản hồi khảo sát: " + data.surveyResponses());
            writer.spacer();

            if (sections.contains("kpi")) {
                writer.heading("Mức độ đạt KPI");
                writer.table(List.of("Chỉ số", "Mục tiêu", "Thực tế", "Hoàn thành"), List.of(
                        List.of("Tăng trưởng người dùng", value(data.targetUsers()), value(data.totalUsers()), percent(achievement(data.totalUsers(), data.targetUsers()))),
                        List.of("Doanh thu", formatMoney(data.targetRevenue()), formatMoney(data.revenue()), percent(achievement(data.revenue(), data.targetRevenue()))),
                        List.of("Khách hàng trả phí", value(data.targetPaidCustomers()), value(data.paidCustomers()), percent(achievement(data.paidCustomers(), data.targetPaidCustomers()))),
                        List.of("Lượt chấm CV", value(data.targetCvAnalyses()), value(data.cvAnalyses()), percent(achievement(data.cvAnalyses(), data.targetCvAnalyses()))),
                        List.of("Lượt phỏng vấn mô phỏng", value(data.targetMockInterviews()), value(data.mockInterviews()), percent(achievement(data.mockInterviews(), data.targetMockInterviews())))
                ));
                writer.spacer();
            }

            if (sections.contains("users")) {
                writer.heading("Báo cáo khách hàng");
                writer.table(List.of("Chỉ số", "Giá trị"), List.of(
                        List.of("Tổng người dùng", value(data.totalUsers())),
                        List.of("Người dùng đã xác thực", value(data.verifiedUsers())),
                        List.of("Người dùng hoạt động", value(data.activeUsers())),
                        List.of("Khách hàng trả phí", value(data.paidCustomers())),
                        List.of("Người dùng miễn phí", value(data.freeUsers()))
                ));
                writer.spacer();
            }

            if (sections.contains("revenue")) {
                writer.heading("Báo cáo gói dịch vụ và doanh thu");
                writer.bullet("Giao dịch thành công: " + data.successfulTransactions());
                writer.bullet("Doanh thu: " + formatMoney(data.revenue()));
                writer.table(List.of("Gói", "Doanh thu", "Khách trả phí"), data.revenueByPlan().entrySet().stream()
                        .map(entry -> List.of(entry.getKey(), formatMoney(entry.getValue()), value(data.paidCustomersByPlan().getOrDefault(entry.getKey(), 0L))))
                        .toList());
                writer.spacer();
            }

            if (sections.contains("usage")) {
                writer.heading("Báo cáo sử dụng tính năng");
                writer.table(List.of("Tính năng", "Số lượt sử dụng"), List.of(
                        List.of("Chấm CV", value(data.cvAnalyses())),
                        List.of("Phỏng vấn mô phỏng", value(data.mockInterviews()))
                ));
                writer.spacer();
            }

            if (sections.contains("survey")) {
                writer.heading("Báo cáo khảo sát trải nghiệm");
                writer.bullet("Tổng phản hồi: " + data.surveyResponses());
                writer.bullet("Mức hài lòng trung bình: " + decimal(data.averageSatisfaction()) + "/5");
                writer.bullet("Tỷ lệ sẵn sàng giới thiệu: " + percent(data.recommendationRate()));
                writer.subheading("Ý kiến người dùng");
                for (SurveyRow survey : data.surveys().stream().limit(12).toList()) {
                    writer.bullet(firstNonBlank(survey.likedMost(), survey.desiredFeatures(), survey.dissatisfaction(), "Không có nhận xét"));
                }
                writer.spacer();
            }

            if (sections.contains("transactions")) {
                writer.heading("Phụ lục giao dịch gần đây");
                writer.table(
                        List.of("ID", "Khách hàng", "STK gửi", "Gói", "Số tiền", "Ngày"),
                        List.of(32f, 132f, 92f, 70f, 86f, 120f),
                        data.transactions().stream()
                        .limit(25)
                        .map(payment -> List.of(
                                value(payment.paymentId()),
                                payment.customerEmail(),
                                safe(payment.senderAccountNumber()),
                                payment.planCode(),
                                formatMoney(payment.amount()),
                                formatInstant(payment.paidAt() == null ? payment.createdAt() : payment.paidAt())
                        ))
                        .toList()
                );
                writer.spacer();
            }

            writer.close();
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            document.save(outputStream);
            return outputStream.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể tạo báo cáo PDF.", ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generateExcel(StartupPerformanceReportRequest request) {
        StartupPerformanceReportData data = buildData(request);

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Sheet summary = workbook.createSheet("Tong quan");
            int rowIndex = 0;
            rowIndex = writeKeyValue(summary, rowIndex, "Báo cáo", "Báo cáo hiệu quả vận hành FitHire", headerStyle);
            rowIndex = writeKeyValue(summary, rowIndex, "Kỳ báo cáo", data.fromDate() + " đến " + data.toDate(), headerStyle);
            rowIndex++;
            rowIndex = writeKeyValue(summary, rowIndex, "Tổng người dùng", data.totalUsers(), headerStyle);
            rowIndex = writeKeyValue(summary, rowIndex, "Người dùng đã xác thực", data.verifiedUsers(), headerStyle);
            rowIndex = writeKeyValue(summary, rowIndex, "Người dùng hoạt động", data.activeUsers(), headerStyle);
            rowIndex = writeKeyValue(summary, rowIndex, "Khách hàng trả phí", data.paidCustomers(), headerStyle);
            rowIndex = writeKeyValue(summary, rowIndex, "Doanh thu", data.revenue(), headerStyle);
            rowIndex = writeKeyValue(summary, rowIndex, "Lượt chấm CV", data.cvAnalyses(), headerStyle);
            rowIndex = writeKeyValue(summary, rowIndex, "Lượt phỏng vấn mô phỏng", data.mockInterviews(), headerStyle);
            rowIndex = writeKeyValue(summary, rowIndex, "Phản hồi khảo sát", data.surveyResponses(), headerStyle);
            autosize(summary, 2);

            Sheet kpi = workbook.createSheet("KPI");
            writeTable(kpi, headerStyle, List.of("Chỉ số", "Mục tiêu", "Thực tế", "Hoàn thành"), List.of(
                    List.of("Tăng trưởng người dùng", value(data.targetUsers()), value(data.totalUsers()), percent(achievement(data.totalUsers(), data.targetUsers()))),
                    List.of("Doanh thu", value(data.targetRevenue()), value(data.revenue()), percent(achievement(data.revenue(), data.targetRevenue()))),
                    List.of("Khách hàng trả phí", value(data.targetPaidCustomers()), value(data.paidCustomers()), percent(achievement(data.paidCustomers(), data.targetPaidCustomers()))),
                    List.of("Lượt chấm CV", value(data.targetCvAnalyses()), value(data.cvAnalyses()), percent(achievement(data.cvAnalyses(), data.targetCvAnalyses()))),
                    List.of("Lượt phỏng vấn mô phỏng", value(data.targetMockInterviews()), value(data.mockInterviews()), percent(achievement(data.mockInterviews(), data.targetMockInterviews())))
            ));

            Sheet transactions = workbook.createSheet("Giao dich");
            writeTable(transactions, headerStyle, List.of("Mã thanh toán", "Khách hàng", "Email", "STK người gửi", "Gói", "Số tiền", "Tiền tệ", "Ngày"), data.transactions().stream()
                    .map(payment -> List.of(
                            value(payment.paymentId()),
                            payment.customerName(),
                            payment.customerEmail(),
                            safe(payment.senderAccountNumber()),
                            payment.planCode(),
                            value(payment.amount()),
                            payment.currency(),
                            formatInstant(payment.paidAt() == null ? payment.createdAt() : payment.paidAt())
                    ))
                    .toList());

            Sheet surveys = workbook.createSheet("Khao sat");
            writeTable(surveys, headerStyle, List.of("Khách hàng", "Email", "Hài lòng", "Giới thiệu", "Thích nhất", "Chưa hài lòng", "Tính năng mong muốn", "Nhóm", "Ngành", "Kinh nghiệm phỏng vấn", "Ngày gửi"), data.surveys().stream()
                    .map(survey -> List.of(
                            survey.customerName(),
                            survey.customerEmail(),
                            value(survey.overallSatisfaction()),
                            value(survey.recommendationLikelihood()),
                            safe(survey.likedMost()),
                            safe(survey.dissatisfaction()),
                            safe(survey.desiredFeatures()),
                            safe(survey.userSegment()),
                            safe(survey.industry()),
                            safe(survey.realInterviewExperience()),
                            survey.createdAt() == null ? "" : survey.createdAt().toString()
                    ))
                    .toList());

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            return outputStream.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể tạo báo cáo Excel.", ex);
        }
    }

    private StartupPerformanceReportData buildData(StartupPerformanceReportRequest request) {
        paymentService.syncRecentSuccessfulPaymentsMissingSenderAccounts();

        LocalDate fromDate = request.fromDate();
        LocalDate toDate = request.toDate();
        if (toDate.isBefore(fromDate)) {
            throw new IllegalArgumentException("Ngày kết thúc phải sau hoặc bằng ngày bắt đầu.");
        }

        List<Payment> successfulPayments = paymentRepository
                .findAllByStatusOrderByCreatedAtDesc(PaymentStatus.SUCCESS);

        List<UserExperienceSurvey> surveys = surveyRepository.findAllByOrderByCreatedAtDesc();

        long totalUsers = userRepository.countByRole(Role.USER);
        long verifiedUsers = userRepository.countByRoleAndEmailVerifiedTrue(Role.USER);
        long activeUsers = userRepository.countByRoleAndStatus(Role.USER, UserStatus.ACTIVE);
        long paidCustomers = successfulPayments.stream()
                .filter(payment -> payment.getUser().getRole() == Role.USER)
                .map(payment -> payment.getUser().getId())
                .distinct()
                .count();
        long revenue = successfulPayments.stream()
                .mapToLong(payment -> payment.getAmount() == null ? 0L : payment.getAmount())
                .sum();
        List<Object[]> featureUsageStats = aiRequestTokenUsageRepository.findFeatureUsageStats();
        long cvAnalyses = featureUsageRequestCount(featureUsageStats, "CV_SCORING");
        long mockInterviews = featureUsageRequestCount(featureUsageStats, "MOCK_INTERVIEW");

        Map<String, Long> revenueByPlan = successfulPayments.stream()
                .collect(Collectors.groupingBy(
                        this::planCode,
                        LinkedHashMap::new,
                        Collectors.summingLong(payment -> payment.getAmount() == null ? 0L : payment.getAmount())
                ));
        Map<String, Long> paidCustomersByPlan = successfulPayments.stream()
                .collect(Collectors.groupingBy(
                        this::planCode,
                        LinkedHashMap::new,
                        Collectors.collectingAndThen(
                                Collectors.mapping(payment -> payment.getUser().getId(), Collectors.toSet()),
                                set -> (long) set.size()
                        )
                ));

        List<TransactionRow> transactionRows = successfulPayments.stream()
                .map(payment -> new TransactionRow(
                        payment.getId(),
                        payment.getUser().getFullName(),
                        payment.getUser().getEmail(),
                        planCode(payment),
                        planName(payment),
                        payment.getAmount(),
                        payment.getCurrency(),
                        payment.getSenderAccountNumber(),
                        payment.getPaidAt(),
                        payment.getCreatedAt()
                ))
                .toList();

        List<SurveyRow> surveyRows = surveys.stream()
                .map(survey -> new SurveyRow(
                        survey.getUser().getFullName(),
                        survey.getUser().getEmail(),
                        survey.getOverallSatisfaction(),
                        survey.getRecommendationLikelihood(),
                        survey.getLikedMost(),
                        survey.getDissatisfaction(),
                        survey.getDesiredFeatures(),
                        survey.getUserSegment(),
                        survey.getIndustry(),
                        survey.getRealInterviewExperience(),
                        survey.getCreatedAt()
                ))
                .toList();

        double averageSatisfaction = surveyRows.stream()
                .map(SurveyRow::overallSatisfaction)
                .filter(value -> value != null)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0);
        double recommendationRate = surveyRows.isEmpty()
                ? 0
                : surveyRows.stream()
                        .filter(survey -> survey.recommendationLikelihood() != null && survey.recommendationLikelihood() >= 4)
                        .count() * 100.0 / surveyRows.size();

        return new StartupPerformanceReportData(
                fromDate,
                toDate,
                request.targetUsers(),
                request.targetRevenue(),
                request.targetPaidCustomers(),
                request.targetCvAnalyses(),
                request.targetMockInterviews(),
                totalUsers,
                verifiedUsers,
                activeUsers,
                paidCustomers,
                Math.max(totalUsers - paidCustomers, 0),
                revenue,
                (long) successfulPayments.size(),
                cvAnalyses,
                mockInterviews,
                (long) surveys.size(),
                averageSatisfaction,
                recommendationRate,
                sortByValueDesc(revenueByPlan),
                sortByValueDesc(paidCustomersByPlan),
                transactionRows,
                surveyRows
        );
    }

    private long featureUsageRequestCount(List<Object[]> featureUsageStats, String useCase) {
        return featureUsageStats.stream()
                .filter(row -> useCase.equals(String.valueOf(row[0])))
                .findFirst()
                .map(row -> toLong(row[2]))
                .orElse(0L);
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }

    private Map<String, Long> sortByValueDesc(Map<String, Long> input) {
        return input.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
    }

    private String planCode(Payment payment) {
        Subscription subscription = payment.getUserSubscription().getSubscription();
        return subscription == null || subscription.getCode() == null ? "UNKNOWN" : subscription.getCode();
    }

    private String planName(Payment payment) {
        Subscription subscription = payment.getUserSubscription().getSubscription();
        return subscription == null || subscription.getName() == null ? "Gói không xác định" : subscription.getName();
    }

    private Set<String> normalizeSections(List<String> sections) {
        if (sections == null || sections.isEmpty()) {
            return DEFAULT_SECTIONS;
        }
        return sections.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(item -> item.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    private double achievement(Long actual, Long target) {
        if (target == null || target <= 0) {
            return 0;
        }
        return (actual == null ? 0 : actual) * 100.0 / target;
    }

    private String percent(Double value) {
        if (value == null || !Double.isFinite(value)) {
            return "--";
        }
        return String.format(Locale.US, "%.1f%%", value);
    }

    private String decimal(Double value) {
        if (value == null || !Double.isFinite(value)) {
            return "0";
        }
        return String.format(Locale.US, "%.1f", value);
    }

    private String formatMoney(Long value) {
        if (value == null) {
            return "--";
        }
        return String.format(Locale.US, "%,d VND", value);
    }

    private String formatInstant(Instant instant) {
        if (instant == null) {
            return "--";
        }
        return instant.toString();
    }

    private String value(Object value) {
        return value == null ? "--" : String.valueOf(value);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private int writeKeyValue(Sheet sheet, int rowIndex, String key, Object value, CellStyle headerStyle) {
        Row row = sheet.createRow(rowIndex);
        Cell keyCell = row.createCell(0);
        keyCell.setCellValue(key);
        keyCell.setCellStyle(headerStyle);
        row.createCell(1).setCellValue(value == null ? "" : String.valueOf(value));
        return rowIndex + 1;
    }

    private void writeTable(Sheet sheet, CellStyle headerStyle, List<String> headers, List<List<String>> rows) {
        Row headerRow = sheet.createRow(0);
        for (int index = 0; index < headers.size(); index++) {
            Cell cell = headerRow.createCell(index);
            cell.setCellValue(headers.get(index));
            cell.setCellStyle(headerStyle);
        }

        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            Row row = sheet.createRow(rowIndex + 1);
            List<String> values = rows.get(rowIndex);
            for (int cellIndex = 0; cellIndex < values.size(); cellIndex++) {
                row.createCell(cellIndex).setCellValue(values.get(cellIndex));
            }
        }
        autosize(sheet, headers.size());
    }

    private void autosize(Sheet sheet, int columns) {
        for (int index = 0; index < columns; index++) {
            sheet.autoSizeColumn(index);
        }
    }

    private final class PdfWriter {
        private final PDDocument document;
        private final PDFont regularFont;
        private final PDFont boldFont;
        private PDPageContentStream content;
        private float y;

        private PdfWriter(PDDocument document) throws IOException {
            this.document = document;
            this.regularFont = loadFont(List.of(
                    "C:\\Windows\\Fonts\\arial.ttf",
                    "C:\\Windows\\Fonts\\segoeui.ttf",
                    "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                    "/usr/share/fonts/truetype/liberation2/LiberationSans-Regular.ttf",
                    "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf"
            ));
            this.boldFont = loadFont(List.of(
                    "C:\\Windows\\Fonts\\arialbd.ttf",
                    "C:\\Windows\\Fonts\\segoeuib.ttf",
                    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                    "/usr/share/fonts/truetype/liberation2/LiberationSans-Bold.ttf",
                    "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"
            ));
            newPage();
        }

        private PDFont loadFont(List<String> candidatePaths) throws IOException {
            for (String path : candidatePaths) {
                File fontFile = new File(path);
                if (fontFile.isFile()) {
                    return PDType0Font.load(document, fontFile);
                }
            }
            throw new IOException("Không tìm thấy font Unicode để xuất PDF tiếng Việt.");
        }

        private void title(String text) throws IOException {
            write(text, boldFont, 20, 24);
        }

        private void heading(String text) throws IOException {
            ensureSpace(48);
            write(text, boldFont, 15, 20);
        }

        private void subheading(String text) throws IOException {
            write(text, boldFont, 12, 16);
        }

        private void text(String text) throws IOException {
            write(text, regularFont, 10, 14);
        }

        private void bullet(String text) throws IOException {
            write("- " + text, regularFont, 10, 14);
        }

        private void spacer() throws IOException {
            ensureSpace(12);
            y -= 8;
        }

        private void table(List<String> headers, List<List<String>> rows) throws IOException {
            if (headers.isEmpty()) {
                return;
            }

            float tableWidth = PDRectangle.LETTER.getWidth() - 80;
            float columnWidth = tableWidth / headers.size();
            List<Float> columnWidths = headers.stream()
                    .map(ignored -> columnWidth)
                    .toList();
            table(headers, columnWidths, rows);
        }

        private void table(List<String> headers, List<Float> columnWidths, List<List<String>> rows) throws IOException {
            if (headers.isEmpty()) {
                return;
            }

            ensureSpace(32);
            writeRow(headers, columnWidths, boldFont);
            for (List<String> row : rows) {
                writeRow(row, columnWidths, regularFont);
            }
        }

        private void writeRow(List<String> cells, List<Float> columnWidths, PDFont font) throws IOException {
            ensureSpace(18);
            float x = 40;
            for (int index = 0; index < cells.size(); index++) {
                float columnWidth = index < columnWidths.size() ? columnWidths.get(index) : 70f;
                String cell = cells.get(index);
                content.beginText();
                content.setFont(font, 8);
                content.newLineAtOffset(x, y);
                content.showText(truncateToWidth(cell, font, 8, columnWidth - 6));
                content.endText();
                x += columnWidth;
            }
            y -= 16;
        }

        private void write(String text, PDFont font, int size, int lineHeight) throws IOException {
            for (String line : wrap(text == null ? "" : text, size)) {
                ensureSpace(lineHeight);
                content.beginText();
                content.setFont(font, size);
                content.newLineAtOffset(40, y);
                content.showText(line);
                content.endText();
                y -= lineHeight;
            }
        }

        private List<String> wrap(String text, int size) {
            int maxLength = size >= 15 ? 62 : 92;
            if (text.length() <= maxLength) {
                return List.of(text);
            }
            return List.of(
                    text.substring(0, maxLength),
                    text.substring(maxLength, Math.min(text.length(), maxLength * 2))
            );
        }

        private String truncate(String text, int maxLength) {
            if (text == null || text.length() <= maxLength) {
                return text == null ? "" : text;
            }
            return text.substring(0, Math.max(0, maxLength - 3)) + "...";
        }

        private String truncateToWidth(String text, PDFont font, int fontSize, float maxWidth) throws IOException {
            String safeText = text == null ? "" : text;
            if (textWidth(safeText, font, fontSize) <= maxWidth) {
                return safeText;
            }

            String suffix = "...";
            float suffixWidth = textWidth(suffix, font, fontSize);
            StringBuilder builder = new StringBuilder();
            for (int index = 0; index < safeText.length(); index++) {
                char next = safeText.charAt(index);
                if (textWidth(builder + String.valueOf(next), font, fontSize) + suffixWidth > maxWidth) {
                    break;
                }
                builder.append(next);
            }
            return builder + suffix;
        }

        private float textWidth(String text, PDFont font, int fontSize) throws IOException {
            return font.getStringWidth(text == null ? "" : text) / 1000 * fontSize;
        }

        private void ensureSpace(float required) throws IOException {
            if (y - required < 40) {
                newPage();
            }
        }

        private void newPage() throws IOException {
            if (content != null) {
                content.close();
            }
            PDPage page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);
            content = new PDPageContentStream(document, page);
            y = PDRectangle.LETTER.getHeight() - 40;
        }

        private void close() throws IOException {
            if (content != null) {
                content.close();
                content = null;
            }
        }
    }
}

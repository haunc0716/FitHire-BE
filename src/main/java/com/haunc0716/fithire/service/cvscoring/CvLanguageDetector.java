package com.haunc0716.fithire.service.cvscoring;

import org.springframework.stereotype.Component;

@Component
public class CvLanguageDetector {

    public String detect(
            String text
    ) {
        String safeText = text == null ? "" : text.trim();
        if (safeText.isBlank()) {
            return "vi";
        }

        if (containsJapanese(safeText)) {
            return "ja";
        }

        if (containsKorean(safeText)) {
            return "ko";
        }

        if (containsChinese(safeText)) {
            return "zh";
        }

        if (looksEnglish(safeText)) {
            return "en";
        }

        if (looksVietnamese(safeText)) {
            return "vi";
        }

        return "en";
    }

    private boolean containsJapanese(
            String text
    ) {
        return text.codePoints().anyMatch(codePoint ->
                (codePoint >= 0x3040 && codePoint <= 0x309F) ||
                        (codePoint >= 0x30A0 && codePoint <= 0x30FF)
        );
    }

    private boolean containsKorean(
            String text
    ) {
        return text.codePoints().anyMatch(codePoint ->
                codePoint >= 0xAC00 && codePoint <= 0xD7AF
        );
    }

    private boolean containsChinese(
            String text
    ) {
        return text.codePoints().anyMatch(codePoint ->
                codePoint >= 0x4E00 && codePoint <= 0x9FFF
        );
    }

    private boolean looksVietnamese(
            String text
    ) {
        String lowerText = text.toLowerCase();

        if (lowerText.matches(".*[ăâđêôơưáàảãạấầẩẫậắằẳẵặéèẻẽẹếềểễệíìỉĩịóòỏõọốồổỗộớờởỡợúùủũụứừửữựýỳỷỹỵ].*")) {
            return true;
        }

        int score = 0;
        String[] hints = {
                "kinh nghiệm", "kỹ năng", "mục tiêu", "học vấn", "dự án",
                "tóm tắt", "liên hệ", "ứng tuyển", "thành tích", "chứng chỉ"
        };

        for (String hint : hints) {
            if (lowerText.contains(hint)) {
                score++;
            }
        }

        return score >= 2;
    }

    private boolean looksEnglish(
            String text
    ) {
        String lowerText = text.toLowerCase();

        int score = 0;
        String[] hints = {
                "experience", "education", "skills", "summary", "objective",
                "projects", "certifications", "profile", "employment", "achievements",
                "software tester", "manual testing", "automation testing"
        };

        for (String hint : hints) {
            if (lowerText.contains(hint)) {
                score++;
            }
        }

        return score >= 2;
    }
}

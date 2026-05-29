package com.haunc0716.fithire.enums;

import java.util.Arrays;

public enum CvDomain {
    TECH("tech", "Kỹ thuật"),
    ANALYTICS("analytics", "Phân tích dữ liệu"),
    SALES("sales", "Kinh doanh"),
    MARKETING("marketing", "Marketing"),
    HR("hr", "Nhân sự"),
    GENERAL("general", "Tổng quát");

    private final String code;
    private final String label;

    CvDomain(
            String code,
            String label
    ) {
        this.code = code;
        this.label = label;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static CvDomain fromCode(
            String rawCode
    ) {
        if (rawCode == null || rawCode.isBlank()) {
            return GENERAL;
        }

        String normalized = rawCode.trim().toLowerCase();

        return Arrays.stream(values())
                .filter(domain -> domain.code.equals(normalized))
                .findFirst()
                .orElse(GENERAL);
    }
}

package com.haunc0716.fithire.configuration;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.cors")
public class CorsProperties {

    /**
     * Danh sách các origin được phép gọi API, phân cách bằng dấu phẩy.
     * Ví dụ: http://localhost:5173,https://fithire-fe.onrender.com
     * Mặc định: http://localhost:5173
     */
    private String allowedOrigins = "http://localhost:5173";

    /**
     * Convert chuỗi CSV thành List<String> để CORS filter dùng.
     */
    public List<String> getAllowedOriginsList() {
        if (allowedOrigins == null || allowedOrigins.isBlank()) {
            return List.of("http://localhost:5173");
        }
        return Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}

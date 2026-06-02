package com.haunc0716.fithire.dto.qa.response;

import com.haunc0716.fithire.entity.Answer;
import com.haunc0716.fithire.entity.User;
import java.time.LocalDateTime;
import java.util.UUID;

public record AnswerResponse(
        UUID answerId,
        UUID questionId,
        AdminInfo admin,
        String content,
        LocalDateTime createdAt
) {
    public record AdminInfo(UUID adminId, String fullName, String email) {}

    public static AnswerResponse from(Answer a, User admin) {
        return new AnswerResponse(
                a.getId(),
                a.getQuestion().getId(),
                admin == null
                        ? null
                        : new AdminInfo(admin.getId(), admin.getFullName(), admin.getEmail()),
                a.getContent(),
                a.getCreatedAt()
        );
    }
}

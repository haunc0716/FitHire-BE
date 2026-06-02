package com.haunc0716.fithire.dto.qa.response;

import com.haunc0716.fithire.entity.Question;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.QuestionStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record QuestionResponse(
        UUID questionId,
        UserInfo user,
        String title,
        String content,
        String category,
        QuestionStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<AnswerResponse> answers
) {
    public record UserInfo(Long userId, String fullName, String email) {}

    public static QuestionResponse from(Question q, User user, List<AnswerResponse> answers) {
        return new QuestionResponse(
                q.getId(),
                user == null
                        ? null
                        : new UserInfo(user.getId(), user.getFullName(), user.getEmail()),
                q.getTitle(),
                q.getContent(),
                q.getCategory(),
                q.getStatus(),
                q.getCreatedAt(),
                q.getUpdatedAt(),
                answers
        );
    }
}

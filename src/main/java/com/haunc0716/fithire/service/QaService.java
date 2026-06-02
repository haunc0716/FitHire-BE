package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.qa.request.CreateAnswerRequest;
import com.haunc0716.fithire.dto.qa.request.CreateQuestionRequest;
import com.haunc0716.fithire.dto.qa.request.UpdateQuestionRequest;
import com.haunc0716.fithire.dto.qa.response.AnswerResponse;
import com.haunc0716.fithire.dto.qa.response.QuestionResponse;
import com.haunc0716.fithire.entity.Answer;
import com.haunc0716.fithire.entity.Question;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.QuestionStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.AnswerRepository;
import com.haunc0716.fithire.repository.QuestionRepository;
import com.haunc0716.fithire.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QaService {

    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final UserRepository userRepository;

    // ---------------- USER ----------------

    @Transactional
    public QuestionResponse createQuestion(Long userId, CreateQuestionRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        Question question = new Question();
        question.setUser(user);
        question.setTitle(request.title().trim());
        question.setContent(request.content().trim());
        question.setCategory(request.category() == null ? null : request.category().trim());
        question.setStatus(QuestionStatus.PENDING);

        Question saved = questionRepository.save(question);
        return QuestionResponse.from(saved, user, List.of());
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> getMyQuestions(Long userId) {
        List<Question> questions = questionRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return questions.stream()
                .map(q -> toResponse(q, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public QuestionResponse getMyQuestion(Long userId, UUID questionId) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        ensureOwner(question, userId);
        return toResponse(question, true);
    }

    @Transactional
    public QuestionResponse updateMyQuestion(Long userId, UUID questionId, UpdateQuestionRequest request) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        ensureOwner(question, userId);
        ensurePending(question);

        question.setTitle(request.title().trim());
        question.setContent(request.content().trim());
        question.setCategory(request.category() == null ? null : request.category().trim());
        Question saved = questionRepository.save(question);
        return toResponse(saved, true);
    }

    @Transactional
    public void deleteMyQuestion(Long userId, UUID questionId) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        ensureOwner(question, userId);
        answerRepository.findByQuestionIdOrderByCreatedAtAsc(questionId)
                .forEach(answerRepository::delete);
        questionRepository.delete(question);
    }

    // ---------------- ADMIN ----------------

    @Transactional(readOnly = true)
    public List<QuestionResponse> getAllQuestions(String keyword) {
        List<Question> questions = (keyword == null || keyword.isBlank())
                ? questionRepository.findAllByOrderByCreatedAtDesc()
                : questionRepository.searchByKeyword(keyword.trim());
        return questions.stream()
                .map(q -> toResponse(q, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public QuestionResponse getQuestionById(UUID questionId) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        return toResponse(question, true);
    }

    @Transactional
    public void deleteQuestionByAdmin(UUID questionId) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        answerRepository.findByQuestionIdOrderByCreatedAtAsc(questionId)
                .forEach(answerRepository::delete);
        questionRepository.delete(question);
    }

    @Transactional
    public AnswerResponse addAnswer(UUID questionId, Long adminId, CreateAnswerRequest request) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Admin not found."));

        Answer answer = new Answer();
        answer.setQuestion(question);
        answer.setAdmin(admin);
        answer.setContent(request.content().trim());
        Answer saved = answerRepository.save(answer);

        question.setStatus(QuestionStatus.ANSWERED);
        questionRepository.save(question);

        return AnswerResponse.from(saved, admin);
    }

    @Transactional
    public QuestionResponse updateQuestionStatus(UUID questionId, QuestionStatus status) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        question.setStatus(status);
        Question saved = questionRepository.save(question);
        return toResponse(saved, true);
    }

    // ---------------- HELPERS ----------------

    private void ensureOwner(Question question, Long userId) {
        if (question.getUser() == null || !question.getUser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập câu hỏi này.");
        }
    }

    private void ensurePending(Question question) {
        if (question.getStatus() != QuestionStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Chỉ có thể chỉnh sửa câu hỏi khi chưa được trả lời.");
        }
    }

    private QuestionResponse toResponse(Question q, boolean includeAnswers) {
        List<AnswerResponse> answerResponses = includeAnswers
                ? answerRepository.findByQuestionIdOrderByCreatedAtAsc(q.getId()).stream()
                        .map(a -> AnswerResponse.from(a, a.getAdmin()))
                        .toList()
                : List.of();
        return QuestionResponse.from(q, q.getUser(), answerResponses);
    }
}

package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.dto.assessment.request.SubmitAssessmentRequest;
import com.haunc0716.fithire.dto.assessment.response.AssessmentQuestionResponse;
import com.haunc0716.fithire.dto.assessment.response.SubmitAssessmentResponse;
import com.haunc0716.fithire.entity.AssessmentAnswer;
import com.haunc0716.fithire.entity.AssessmentAttempt;
import com.haunc0716.fithire.entity.AssessmentQuestionOption;
import com.haunc0716.fithire.entity.BaseEntity;
import com.haunc0716.fithire.entity.Tag;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.entity.UserTag;
import com.haunc0716.fithire.enums.AssessmentStatus;
import com.haunc0716.fithire.enums.CultureType;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.AssessmentAnswerRepository;
import com.haunc0716.fithire.repository.AssessmentAttemptRepository;
import com.haunc0716.fithire.repository.AssessmentQuestionOptionRepository;
import com.haunc0716.fithire.repository.AssessmentQuestionRepository;
import com.haunc0716.fithire.repository.TagRepository;
import com.haunc0716.fithire.repository.UserRepository;
import com.haunc0716.fithire.repository.UserTagRepository;
import com.haunc0716.fithire.service.AssessmentService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AssessmentServiceImpl implements AssessmentService {

    private static final String SOURCE_ASSESSMENT = "CULTURAL_FIT_ASSESSMENT";

    @Override
    public List<AssessmentQuestionResponse> getActiveQuestions() {
        var questions = questionRepository.findByActiveTrueOrderByDisplayOrderAsc();
        var questionIds = questions.stream().map(BaseEntity::getId).toList();
        var optionByQuestion = questionOptionRepository.findByQuestionIdIn(questionIds).stream()
                .collect(java.util.stream.Collectors.groupingBy(o -> o.getQuestion().getId()));

        return questions.stream().map(q -> new AssessmentQuestionResponse(
                q.getId(),
                q.getCode(),
                q.getContent(),
                q.getDisplayOrder(),
                optionByQuestion.getOrDefault(q.getId(), List.of()).stream()
                        .sorted(Comparator.comparing(AssessmentQuestionOption::getOptionLabel))
                        .map(o -> new AssessmentQuestionResponse.OptionItem(o.getId(), o.getOptionLabel(), o.getContent()))
                        .toList()
        )).toList();
    }

    private final UserRepository userRepository;
    private final AssessmentQuestionRepository questionRepository;
    private final AssessmentQuestionOptionRepository questionOptionRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final AssessmentAnswerRepository answerRepository;
    private final TagRepository tagRepository;
    private final UserTagRepository userTagRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public SubmitAssessmentResponse submitAnswers(Long userId, SubmitAssessmentRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        if (request.answers() == null || request.answers().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Answers must not be empty.");
        }

        List<UUID> optionIds = request.answers().stream().map(SubmitAssessmentRequest.AnswerItem::selectedOptionId).toList();
        Map<UUID, AssessmentQuestionOption> optionMap = questionOptionRepository.findAllById(optionIds)
                .stream()
                .collect(java.util.stream.Collectors.toMap(BaseEntity::getId, o -> o));

        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setUser(user);
        attempt.setStartedAt(LocalDateTime.now());
        attempt.setSubmittedAt(LocalDateTime.now());
        attempt.setStatus(AssessmentStatus.SUBMITTED);

        EnumMap<CultureType, Integer> scores = new EnumMap<>(CultureType.class);
        for (CultureType cultureType : CultureType.values()) {
            scores.put(cultureType, 0);
        }

        AssessmentAttempt savedAttempt = attemptRepository.save(attempt);
        List<AssessmentAnswer> answers = new ArrayList<>();

        for (SubmitAssessmentRequest.AnswerItem answerItem : request.answers()) {
            AssessmentQuestionOption option = optionMap.get(answerItem.selectedOptionId());
            if (option == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid selectedOptionId: " + answerItem.selectedOptionId());
            }
            if (!option.getQuestion().getId().equals(answerItem.questionId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Question and option mismatch.");
            }

            AssessmentAnswer answer = new AssessmentAnswer();
            answer.setAttempt(savedAttempt);
            answer.setQuestion(option.getQuestion());
            answer.setSelectedOption(option);
            answer.setMappedCulture(option.getCultureType());
            answer.setScoreDelta(option.getScoreValue());
            answers.add(answer);

            scores.put(option.getCultureType(), scores.get(option.getCultureType()) + option.getScoreValue());
        }

        answerRepository.saveAll(answers);

        List<Map.Entry<CultureType, Integer>> ranking = scores.entrySet().stream()
                .sorted(Map.Entry.<CultureType, Integer>comparingByValue(Comparator.reverseOrder()))
                .toList();

        CultureType primary = ranking.get(0).getKey();
        Integer topScore = ranking.get(0).getValue();
        List<CultureType> topCultures = ranking.stream()
                .filter(entry -> entry.getValue().equals(topScore))
                .map(Map.Entry::getKey)
                .toList();

        CultureType secondary = topCultures.size() > 1 ? topCultures.get(1) : null;
        boolean hybrid = topCultures.size() > 1;

        savedAttempt.setResultPrimary(primary);
        savedAttempt.setResultSecondary(secondary);
        savedAttempt.setHybridProfile(hybrid);
        savedAttempt.setResultJson(toJson(scores));
        attemptRepository.save(savedAttempt);

        assignTags(user, topCultures, scores);

        user.setHasTag(userTagRepository.existsByUserId(user.getId()));

        // Award 2 free CV scans if not already rewarded
        if (user.getCulturalFitRewarded() == null || !user.getCulturalFitRewarded()) {
            user.setBonusCvScans(user.getBonusCvScans() == null ? 2 : user.getBonusCvScans() + 2);
            user.setCulturalFitRewarded(true);
        }

        userRepository.save(user);

        return new SubmitAssessmentResponse(savedAttempt.getId(), true, user.getHasTag());
    }

    private void assignTags(User user, List<CultureType> topCultures, Map<CultureType, Integer> scores) {
        for (CultureType cultureType : topCultures) {
            List<Tag> tags = tagRepository.findByCultureTypeAndActiveTrue(cultureType);
            for (Tag tag : tags) {
                UserTag userTag = userTagRepository.findByUserAndTagAndSource(user, tag, SOURCE_ASSESSMENT)
                        .orElseGet(UserTag::new);
                userTag.setUser(user);
                userTag.setTag(tag);
                userTag.setSource(SOURCE_ASSESSMENT);
                userTag.setScore(scores.getOrDefault(cultureType, 0).doubleValue());
                userTagRepository.save(userTag);
            }
        }
    }

    private String toJson(Map<CultureType, Integer> scores) {
        try {
            return objectMapper.writeValueAsString(scores);
        } catch (JsonProcessingException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot serialize assessment result.");
        }
    }
}

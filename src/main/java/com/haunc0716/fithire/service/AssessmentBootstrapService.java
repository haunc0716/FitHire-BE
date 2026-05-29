package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.AssessmentQuestion;
import com.haunc0716.fithire.entity.AssessmentQuestionOption;
import com.haunc0716.fithire.entity.Tag;
import com.haunc0716.fithire.enums.CultureType;
import com.haunc0716.fithire.enums.TagType;
import com.haunc0716.fithire.repository.AssessmentQuestionOptionRepository;
import com.haunc0716.fithire.repository.AssessmentQuestionRepository;
import com.haunc0716.fithire.repository.TagRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AssessmentBootstrapService implements ApplicationRunner {

    private final TagRepository tagRepository;
    private final AssessmentQuestionRepository questionRepository;
    private final AssessmentQuestionOptionRepository optionRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedCultureTags();
        seedQuestions();
    }

    private void seedCultureTags() {
        upsertTag("CLAN", "Clan Culture", "Văn hóa Gia đình", CultureType.CLAN);
        upsertTag("ADHOCRACY", "Adhocracy Culture", "Văn hóa Sáng tạo", CultureType.ADHOCRACY);
        upsertTag("MARKET", "Market Culture", "Văn hóa Thị trường", CultureType.MARKET);
        upsertTag("HIERARCHY", "Hierarchy Culture", "Văn hóa Thứ bậc", CultureType.HIERARCHY);
    }

    private void upsertTag(String code, String name, String description, CultureType cultureType) {
        Tag tag = tagRepository.findByCode(code).orElseGet(Tag::new);
        tag.setCode(code);
        tag.setName(name);
        tag.setDescription(description);
        tag.setType(TagType.CULTURE);
        tag.setCultureType(cultureType);
        tag.setActive(true);
        tagRepository.save(tag);
    }

    private void seedQuestions() {
        seedQuestion(
                "CF_Q1", 1,
                "Khi bắt đầu một dự án mới được giao, việc đầu tiên bạn muốn làm nhất là gì?",
                List.of(
                        new OptionSeed("A", "Ngồi lại cùng cả đội để mọi người chia sẻ góc nhìn, phân chia công việc sao cho ai cũng thoải mái và sẵn sàng hỗ trợ nhau.", CultureType.CLAN),
                        new OptionSeed("B", "Nghiên cứu kỹ các quy chuẩn, tài liệu hướng dẫn sẵn có của công ty để lập kế hoạch chi tiết từng bước theo đúng quy trình.", CultureType.HIERARCHY),
                        new OptionSeed("C", "Tìm kiếm các ý tưởng độc đáo, thử nghiệm cách tiếp cận mới lạ chưa ai làm trước đây, chấp nhận có thể sai sót để bứt phá.", CultureType.ADHOCRACY),
                        new OptionSeed("D", "Làm rõ ngay KPI, các cột mốc tiến độ và mục tiêu số liệu cuối cùng cần đạt được để tập trung tối đa hiệu suất.", CultureType.MARKET)
                )
        );
        seedQuestion(
                "CF_Q2", 2,
                "Một đồng nghiệp trong nhóm đưa ra một ý tưởng cải tiến công việc nhưng có tính rủi ro cao (chưa ai từng làm), bạn sẽ phản ứng thế nào?",
                List.of(
                        new OptionSeed("A", "Đánh giá xem ý tưởng đó có giúp nhóm tối ưu hóa kết quả, vượt qua đối thủ hoặc gia tăng hiệu suất ngay lập tức hay không.", CultureType.MARKET),
                        new OptionSeed("B", "Ủng hộ và khuyến khích bạn đó thử nghiệm ngay, vì bạn tin rằng không đổi mới và ngại rủi ro thì không thể phát triển.", CultureType.ADHOCRACY),
                        new OptionSeed("C", "Thảo luận nhẹ nhàng với cả nhóm xem mọi người có sẵn sàng san sẻ công việc để cùng hỗ trợ bạn đó thực hiện hay không.", CultureType.CLAN),
                        new OptionSeed("D", "Đề xuất đưa ý tưởng vào quy trình kiểm duyệt, đánh giá rủi ro theo đúng tiêu chuẩn công ty trước khi áp dụng chính thức.", CultureType.HIERARCHY)
                )
        );
    }

    private void seedQuestion(String code, int order, String content, List<OptionSeed> options) {
        AssessmentQuestion question = questionRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
                .filter(q -> code.equals(q.getCode()))
                .findFirst()
                .orElseGet(AssessmentQuestion::new);

        question.setCode(code);
        question.setDisplayOrder(order);
        question.setContent(content);
        question.setActive(true);
        question = questionRepository.save(question);

        for (OptionSeed seed : options) {
            AssessmentQuestionOption option = optionRepository.findByQuestionIdIn(List.of(question.getId())).stream()
                    .filter(o -> o.getOptionLabel().equals(seed.label()))
                    .findFirst()
                    .orElseGet(AssessmentQuestionOption::new);

            option.setQuestion(question);
            option.setOptionLabel(seed.label());
            option.setContent(seed.content());
            option.setCultureType(seed.cultureType());
            option.setScoreValue(1);
            optionRepository.save(option);
        }
    }

    private record OptionSeed(String label, String content, CultureType cultureType) {}
}

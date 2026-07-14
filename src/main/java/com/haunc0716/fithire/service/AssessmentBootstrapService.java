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
        seedQuestion(
                "CF_Q3", 3,
                "Đối với bạn, một ngày làm việc \"hoàn hảo\" và đem lại nhiều năng lượng nhất là khi:",
                List.of(
                        new OptionSeed("A", "Bạn hoàn thành xuất sắc vượt chỉ tiêu đề ra, đạt KPI tối đa và cảm thấy mình đang dẫn đầu trong công việc.", CultureType.MARKET),
                        new OptionSeed("B", "Cả đội phối hợp vui vẻ, bạn giúp đỡ được đồng nghiệp hoặc cùng nhau giải tỏa được áp lực công việc, không khí như gia đình.", CultureType.CLAN),
                        new OptionSeed("C", "Bạn tìm ra giải pháp cho một bài toán khó bằng tư duy đột phá, hoặc tự do thử nghiệm một công cụ hoặc công nghệ mới.", CultureType.ADHOCRACY),
                        new OptionSeed("D", "Mọi công việc diễn ra trơn tru, đúng tiến độ kế hoạch, không có sự cố bất ngờ và tuân thủ đúng quy định đề ra.", CultureType.HIERARCHY)
                )
        );
        seedQuestion(
                "CF_Q4", 4,
                "Sếp đột ngột thông báo thay đổi toàn bộ kế hoạch của tháng này do thị trường biến động mạnh. Phản ứng đầu tiên của bạn là gì?",
                List.of(
                        new OptionSeed("A", "Nhanh chóng chấp nhận và thích nghi, coi đây là cơ hội để thử nghiệm các cách làm linh hoạt, sáng tạo mới.", CultureType.ADHOCRACY),
                        new OptionSeed("B", "Chờ đợi văn bản hướng dẫn chi tiết hoặc quy trình mới từ các cấp quản lý để triển khai đồng bộ, tránh làm sai sót.", CultureType.HIERARCHY),
                        new OptionSeed("C", "Tổ chức một buổi họp nhanh để động viên tinh thần mọi người, cùng nhau san sẻ áp lực và tìm giải pháp chung để không ai bị bỏ lại.", CultureType.CLAN),
                        new OptionSeed("D", "Tập trung ngay vào việc điều chỉnh lại các mục tiêu số liệu, tìm mọi phương án hành động để đảm bảo kết quả cuối cùng không bị sụt giảm.", CultureType.MARKET)
                )
        );
        seedQuestion(
                "CF_Q5", 5,
                "Cách bạn mong muốn cấp trên ghi nhận và đánh giá năng lực của mình tại nơi làm việc là:",
                List.of(
                        new OptionSeed("A", "Dựa trên sự gắn kết, tinh thần đồng đội và những đóng góp xây dựng mối quan hệ nội bộ tốt đẹp của bạn.", CultureType.CLAN),
                        new OptionSeed("B", "Dựa trên những sáng kiến độc đáo, tư duy đổi mới và khả năng giải quyết các vấn đề phức tạp một cách linh hoạt.", CultureType.ADHOCRACY),
                        new OptionSeed("C", "Dựa trên số liệu thực tế, kết quả công việc vượt trội và hiệu suất đạt được so với mục tiêu chung.", CultureType.MARKET),
                        new OptionSeed("D", "Dựa trên sự trung thành, tinh thần trách nhiệm, khả năng duy trì sự ổn định và tuân thủ quy trình của tổ chức.", CultureType.HIERARCHY)
                )
        );
        seedQuestion(
                "CF_Q6", 6,
                "Khi xảy ra xung đột hoặc bất đồng ý kiến gay gắt giữa các thành viên trong một buổi họp nhóm, bạn có xu hướng xử lý thế nào?",
                List.of(
                        new OptionSeed("A", "Tập trung vào mục tiêu cốt lõi: Ý kiến nào giúp tối ưu hóa kết quả và đạt mục tiêu nhanh nhất thì chọn, tạm gạt bỏ cảm xúc cá nhân.", CultureType.MARKET),
                        new OptionSeed("B", "Tìm cách xoa dịu, lắng nghe cảm xúc của các bên để tìm giải pháp dung hòa, giữ gìn sự hòa thuận và tình cảm đồng nghiệp.", CultureType.CLAN),
                        new OptionSeed("C", "Dựa vào các quy định sẵn có, phân cấp quyền quyết định (ai chịu trách nhiệm chính) hoặc quy trình biểu quyết công bằng để chốt.", CultureType.HIERARCHY),
                        new OptionSeed("D", "Khuyến khích mọi người tranh luận thẳng thắn, đưa ra các góc nhìn táo bạo, coi va chạm là cơ hội để tìm ra hướng đi mới mẻ hơn.", CultureType.ADHOCRACY)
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

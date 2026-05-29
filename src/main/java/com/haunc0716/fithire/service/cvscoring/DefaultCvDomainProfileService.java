package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.enums.CvDomain;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DefaultCvDomainProfileService implements CvDomainProfileService {

    private final Map<CvDomain, CvDomainProfile> profiles;

    public DefaultCvDomainProfileService() {
        this.profiles = buildProfiles();
    }

    @Override
    public CvDomainProfile getProfile(
            CvDomain domain
    ) {
        CvDomain safeDomain = domain == null ? CvDomain.GENERAL : domain;
        return profiles.getOrDefault(
                safeDomain,
                profiles.get(CvDomain.GENERAL)
        );
    }

    @Override
    public List<CvDomainProfile> getAllProfiles() {
        return List.copyOf(profiles.values());
    }

    private Map<CvDomain, CvDomainProfile> buildProfiles() {
        Map<CvDomain, CvDomainProfile> map = new LinkedHashMap<>();

        map.put(
                CvDomain.TECH,
                profile(
                        CvDomain.TECH,
                        "technical_rubric",
                        "Technical Rubric",
                        15,
                        20,
                        35,
                        30,
                        List.of(
                                "backend", "frontend", "fullstack", "software engineer", "developer",
                                "java", "spring", "react", "node", "microservice", "api", "docker",
                                "kubernetes", "aws", "sql", "database", "devops", "ci/cd"
                        ),
                        List.of(
                                "java", "spring boot", "rest api", "microservices", "react", "nodejs",
                                "typescript", "javascript", "python", "golang", "docker", "kubernetes",
                                "aws", "azure", "gcp", "postgresql", "mysql", "mongodb", "redis",
                                "graphql", "kafka", "ci/cd", "unit test", "system design", "security"
                        ),
                        List.of(
                                "developed", "implemented", "optimized", "designed", "built",
                                "deployed", "refactored", "automated", "integrated", "led"
                        ),
                        List.of(
                                "api", "architecture", "microservice", "scalability", "performance",
                                "latency", "deployment", "monitoring", "code quality", "cloud"
                        ),
                        List.of(
                                "Mức độ phù hợp technical keywords",
                                "Chiều sâu kiến trúc, hệ thống, công nghệ",
                                "Thành tựu có số liệu hiệu năng hoặc quy mô",
                                "Tính rõ ràng của vai trò và phạm vi kỹ thuật"
                        )
                )
        );

        map.put(
                CvDomain.ANALYTICS,
                profile(
                        CvDomain.ANALYTICS,
                        "analytics_rubric",
                        "Analytics Rubric",
                        15,
                        20,
                        30,
                        35,
                        List.of(
                                "data analyst", "business analyst", "analytics", "sql", "python",
                                "power bi", "tableau", "dashboard", "etl", "data cleaning",
                                "forecast", "insight", "kpi analysis", "ab testing"
                        ),
                        List.of(
                                "sql", "python", "excel", "power bi", "tableau", "data visualization",
                                "dashboard", "etl", "data warehouse", "data modeling", "statistics",
                                "ab testing", "cohort analysis", "forecasting", "hypothesis testing",
                                "business insight", "data quality", "reporting automation"
                        ),
                        List.of(
                                "analyzed", "modeled", "visualized", "optimized", "forecasted",
                                "identified", "designed", "delivered", "automated", "improved"
                        ),
                        List.of(
                                "insight", "conversion", "retention", "churn", "funnel", "cohort",
                                "dashboard", "kpi", "forecast", "accuracy", "business outcome"
                        ),
                        List.of(
                                "Năng lực phân tích dữ liệu và tư duy giải quyết vấn đề",
                                "Kinh nghiệm dùng công cụ phân tích/BI",
                                "Khả năng diễn giải insight thành tác động kinh doanh",
                                "Mức độ định lượng kết quả bằng KPI rõ ràng"
                        )
                )
        );

        map.put(
                CvDomain.SALES,
                profile(
                        CvDomain.SALES,
                        "sales_rubric",
                        "Sales Rubric",
                        10,
                        10,
                        25,
                        55,
                        List.of(
                                "sales", "business development", "account executive", "kpi",
                                "revenue", "quota", "pipeline", "lead generation", "crm",
                                "client", "negotiation", "closing", "upsell", "b2b", "b2c"
                        ),
                        List.of(
                                "sales pipeline", "lead generation", "prospecting", "crm",
                                "customer relationship", "revenue growth", "quota attainment",
                                "negotiation", "closing", "upsell", "cross-sell", "client acquisition",
                                "deal conversion", "sales target", "business development", "account management"
                        ),
                        List.of(
                                "achieved", "closed", "generated", "expanded", "negotiated",
                                "managed", "increased", "retained", "acquired", "delivered"
                        ),
                        List.of(
                                "revenue", "kpi", "quota", "conversion", "pipeline", "deal value",
                                "win rate", "client retention", "customer satisfaction", "growth"
                        ),
                        List.of(
                                "Tác động doanh số, doanh thu, tỷ lệ chốt",
                                "Năng lực phát triển khách hàng và mở rộng tài khoản",
                                "Kỹ năng đàm phán, quản lý pipeline, CRM",
                                "Khả năng trình bày kết quả bằng KPI và số liệu cụ thể"
                        )
                )
        );

        map.put(
                CvDomain.MARKETING,
                profile(
                        CvDomain.MARKETING,
                        "marketing_rubric",
                        "Marketing Rubric",
                        10,
                        15,
                        25,
                        50,
                        List.of(
                                "marketing", "digital marketing", "seo", "sem", "facebook ads",
                                "google ads", "content marketing", "branding", "campaign",
                                "performance marketing", "social media", "email marketing"
                        ),
                        List.of(
                                "seo", "sem", "facebook ads", "google ads", "branding", "campaign planning",
                                "content marketing", "social media", "email marketing", "marketing funnel",
                                "cac", "roas", "cpl", "conversion rate", "audience targeting",
                                "a/b testing", "market research", "lead nurturing"
                        ),
                        List.of(
                                "planned", "executed", "launched", "optimized", "managed",
                                "increased", "improved", "analyzed", "coordinated", "delivered"
                        ),
                        List.of(
                                "campaign", "roas", "cac", "ctr", "conversion", "engagement",
                                "reach", "impressions", "brand awareness", "lead quality"
                        ),
                        List.of(
                                "Năng lực lập kế hoạch và tối ưu chiến dịch",
                                "Hiệu quả chuyển đổi và chi phí theo mục tiêu",
                                "Độ rõ ràng của chiến lược nội dung/thương hiệu",
                                "Mức độ đo lường hiệu quả bằng campaign metrics"
                        )
                )
        );

        map.put(
                CvDomain.HR,
                profile(
                        CvDomain.HR,
                        "hr_rubric",
                        "HR Rubric",
                        10,
                        20,
                        25,
                        45,
                        List.of(
                                "human resources", "hr", "recruitment", "talent acquisition",
                                "onboarding", "employee engagement", "payroll", "performance review",
                                "training", "c&b", "labor law"
                        ),
                        List.of(
                                "recruitment", "talent acquisition", "sourcing", "onboarding",
                                "employee relations", "performance management", "payroll", "c&b",
                                "training & development", "hr policy", "labor law compliance",
                                "ats", "headhunting", "interview coordination", "employer branding"
                        ),
                        List.of(
                                "recruited", "coordinated", "implemented", "managed", "resolved",
                                "improved", "organized", "supported", "developed", "delivered"
                        ),
                        List.of(
                                "time-to-hire", "offer acceptance", "retention", "headcount",
                                "onboarding completion", "employee satisfaction", "attrition", "compliance"
                        ),
                        List.of(
                                "Kinh nghiệm tuyển dụng theo quy mô và tốc độ",
                                "Khả năng vận hành quy trình nhân sự end-to-end",
                                "Mức độ làm chủ chính sách, quan hệ lao động, tuân thủ",
                                "Khả năng định lượng kết quả HR bằng chỉ số phù hợp"
                        )
                )
        );

        map.put(
                CvDomain.GENERAL,
                profile(
                        CvDomain.GENERAL,
                        "general_rubric",
                        "General Rubric",
                        20,
                        30,
                        15,
                        35,
                        List.of(),
                        List.of(
                                "achievement", "kpi", "communication", "leadership", "project",
                                "problem solving", "teamwork", "analysis", "planning", "execution"
                        ),
                        List.of(
                                "led", "managed", "improved", "delivered", "developed",
                                "achieved", "coordinated", "supported", "organized", "implemented"
                        ),
                        List.of(
                                "kpi", "outcome", "impact", "growth", "quality", "efficiency",
                                "customer", "stakeholder", "project result", "measurable result"
                        ),
                        List.of(
                                "Tính rõ ràng về vai trò và phạm vi công việc",
                                "Mức độ định lượng thành tựu bằng số liệu",
                                "Khả năng trình bày kỹ năng cốt lõi theo ngữ cảnh",
                                "Bố cục CV thân thiện với ATS và dễ đọc"
                        )
                )
        );

        return map;
    }

    private CvDomainProfile profile(
            CvDomain domain,
            String rubricCode,
            String rubricName,
            int formatWeight,
            int sectionWeight,
            int keywordWeight,
            int contentWeight,
            List<String> detectionKeywords,
            List<String> keywordLibrary,
            List<String> actionVerbs,
            List<String> domainSignals,
            List<String> aiFocusAreas
    ) {
        return CvDomainProfile.builder()
                .domain(domain)
                .rubricCode(rubricCode)
                .rubricName(rubricName)
                .formatWeight(formatWeight)
                .sectionWeight(sectionWeight)
                .keywordWeight(keywordWeight)
                .contentWeight(contentWeight)
                .detectionKeywords(detectionKeywords)
                .keywordLibrary(keywordLibrary)
                .actionVerbs(actionVerbs)
                .domainSignals(domainSignals)
                .aiFocusAreas(aiFocusAreas)
                .build();
    }
}

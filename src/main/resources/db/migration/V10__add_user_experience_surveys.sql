CREATE TABLE IF NOT EXISTS user_experience_surveys (
    id UUID PRIMARY KEY,
    user_id BIGINT NOT NULL,
    mock_interview_session_id UUID,
    overall_satisfaction INT NOT NULL,
    recommendation_likelihood INT NOT NULL,
    cv_analysis_rating INT,
    cv_analysis_usefulness INT,
    mock_interview_rating INT,
    mock_interview_usefulness INT,
    career_recommendation_rating INT,
    career_recommendation_usefulness INT,
    interface_ease INT NOT NULL,
    feature_discoverability INT NOT NULL,
    ai_response_speed INT NOT NULL,
    ai_result_clarity INT NOT NULL,
    liked_most TEXT,
    dissatisfaction TEXT,
    desired_features TEXT,
    user_segment VARCHAR(80),
    industry VARCHAR(120),
    real_interview_experience VARCHAR(80),
    reward_cv_scans INT NOT NULL DEFAULT 3,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT uk_user_experience_surveys_user UNIQUE (user_id),
    CONSTRAINT fk_user_experience_surveys_user
        FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_user_experience_surveys_mock_session
        FOREIGN KEY (mock_interview_session_id) REFERENCES mock_interview_sessions(id),
    CONSTRAINT ck_user_experience_surveys_overall
        CHECK (overall_satisfaction BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_recommend
        CHECK (recommendation_likelihood BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_cv_rating
        CHECK (cv_analysis_rating IS NULL OR cv_analysis_rating BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_cv_usefulness
        CHECK (cv_analysis_usefulness IS NULL OR cv_analysis_usefulness BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_mock_rating
        CHECK (mock_interview_rating IS NULL OR mock_interview_rating BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_mock_usefulness
        CHECK (mock_interview_usefulness IS NULL OR mock_interview_usefulness BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_career_rating
        CHECK (career_recommendation_rating IS NULL OR career_recommendation_rating BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_career_usefulness
        CHECK (career_recommendation_usefulness IS NULL OR career_recommendation_usefulness BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_interface
        CHECK (interface_ease BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_discoverability
        CHECK (feature_discoverability BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_speed
        CHECK (ai_response_speed BETWEEN 1 AND 5),
    CONSTRAINT ck_user_experience_surveys_clarity
        CHECK (ai_result_clarity BETWEEN 1 AND 5)
);;

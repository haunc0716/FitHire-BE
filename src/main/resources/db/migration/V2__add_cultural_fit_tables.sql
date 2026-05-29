ALTER TABLE users
    ADD COLUMN IF NOT EXISTS has_tag BOOLEAN NOT NULL DEFAULT FALSE;;

CREATE TABLE IF NOT EXISTS tags (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    type VARCHAR(30) NOT NULL,
    culture_type VARCHAR(20),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_tags_code UNIQUE (code)
);;

CREATE TABLE IF NOT EXISTS assessment_questions (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    code VARCHAR(50) NOT NULL,
    content TEXT NOT NULL,
    display_order INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_assessment_questions_code UNIQUE (code)
);;

CREATE TABLE IF NOT EXISTS assessment_question_options (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    question_id UUID NOT NULL,
    option_label VARCHAR(10) NOT NULL,
    content TEXT NOT NULL,
    culture_type VARCHAR(20) NOT NULL,
    score_value INTEGER NOT NULL DEFAULT 1,
    CONSTRAINT fk_assessment_option_question FOREIGN KEY (question_id) REFERENCES assessment_questions(id),
    CONSTRAINT uk_assessment_options_question_label UNIQUE (question_id, option_label)
);;

CREATE TABLE IF NOT EXISTS assessment_attempts (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    user_id BIGINT NOT NULL,
    started_at TIMESTAMP,
    submitted_at TIMESTAMP,
    result_primary VARCHAR(20),
    result_secondary VARCHAR(20),
    hybrid_profile BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL,
    result_json TEXT,
    CONSTRAINT fk_assessment_attempt_user FOREIGN KEY (user_id) REFERENCES users(id)
);;

CREATE TABLE IF NOT EXISTS assessment_answers (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    attempt_id UUID NOT NULL,
    question_id UUID NOT NULL,
    selected_option_id UUID NOT NULL,
    mapped_culture VARCHAR(20) NOT NULL,
    score_delta INTEGER NOT NULL DEFAULT 1,
    CONSTRAINT fk_assessment_answer_attempt FOREIGN KEY (attempt_id) REFERENCES assessment_attempts(id),
    CONSTRAINT fk_assessment_answer_question FOREIGN KEY (question_id) REFERENCES assessment_questions(id),
    CONSTRAINT fk_assessment_answer_option FOREIGN KEY (selected_option_id) REFERENCES assessment_question_options(id),
    CONSTRAINT uk_assessment_answers_attempt_question UNIQUE (attempt_id, question_id)
);;

CREATE TABLE IF NOT EXISTS user_tags (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    user_id BIGINT NOT NULL,
    tag_id UUID NOT NULL,
    score DOUBLE PRECISION,
    source VARCHAR(100),
    CONSTRAINT fk_user_tags_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_user_tags_tag FOREIGN KEY (tag_id) REFERENCES tags(id),
    CONSTRAINT uk_user_tags_user_tag_source UNIQUE (user_id, tag_id, source)
);;

CREATE INDEX IF NOT EXISTS idx_assessment_attempt_user ON assessment_attempts(user_id);;
CREATE INDEX IF NOT EXISTS idx_assessment_answer_attempt ON assessment_answers(attempt_id);;
CREATE INDEX IF NOT EXISTS idx_user_tags_user ON user_tags(user_id);;
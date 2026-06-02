CREATE TABLE IF NOT EXISTS questions (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    user_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    category VARCHAR(100),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    CONSTRAINT fk_questions_user FOREIGN KEY (user_id) REFERENCES users(id)
);;

CREATE TABLE IF NOT EXISTS answers (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    question_id UUID NOT NULL,
    admin_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    CONSTRAINT fk_answers_question FOREIGN KEY (question_id) REFERENCES questions(id),
    CONSTRAINT fk_answers_admin FOREIGN KEY (admin_id) REFERENCES users(id)
);;

CREATE INDEX IF NOT EXISTS idx_questions_user ON questions(user_id);;
CREATE INDEX IF NOT EXISTS idx_questions_status ON questions(status);;
CREATE INDEX IF NOT EXISTS idx_answers_question ON answers(question_id);;

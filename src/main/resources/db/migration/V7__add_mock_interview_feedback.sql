CREATE TABLE IF NOT EXISTS mock_interview_feedback (
    id UUID PRIMARY KEY,
    interview_id UUID NOT NULL,
    user_id BIGINT NOT NULL,
    rating INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    comment TEXT,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP,
    CONSTRAINT fk_mock_interview_feedback_interview FOREIGN KEY (interview_id) REFERENCES mock_interview_sessions(id),
    CONSTRAINT fk_mock_interview_feedback_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT chk_mock_interview_feedback_status CHECK (status IN ('POSITIVE', 'NEUTRAL', 'NEGATIVE'))
);;

CREATE INDEX IF NOT EXISTS idx_mock_interview_feedback_interview_id ON mock_interview_feedback(interview_id);;
CREATE INDEX IF NOT EXISTS idx_mock_interview_feedback_user_id ON mock_interview_feedback(user_id);;

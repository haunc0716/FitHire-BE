CREATE TABLE IF NOT EXISTS mock_interview_feedbacks (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    session_id UUID NOT NULL,
    overall_rating INTEGER NOT NULL,
    realism_rating INTEGER NOT NULL,
    question_quality_rating INTEGER NOT NULL,
    ai_feedback_rating INTEGER NOT NULL,
    liked_most TEXT,
    improvement_suggestion TEXT,
    additional_comment TEXT
);;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'mock_interview_feedbacks'::regclass
          AND conname = 'fk_mock_interview_feedbacks_session'
    ) THEN
        ALTER TABLE mock_interview_feedbacks
            ADD CONSTRAINT fk_mock_interview_feedbacks_session
            FOREIGN KEY (session_id) REFERENCES mock_interview_sessions(id);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'mock_interview_feedbacks'::regclass
          AND conname = 'uk_mock_interview_feedbacks_session'
    ) THEN
        ALTER TABLE mock_interview_feedbacks
            ADD CONSTRAINT uk_mock_interview_feedbacks_session
            UNIQUE (session_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'mock_interview_feedbacks'::regclass
          AND conname = 'mock_interview_feedbacks_rating_check'
    ) THEN
        ALTER TABLE mock_interview_feedbacks
            ADD CONSTRAINT mock_interview_feedbacks_rating_check
            CHECK (
                overall_rating BETWEEN 1 AND 5
                AND realism_rating BETWEEN 1 AND 5
                AND question_quality_rating BETWEEN 1 AND 5
                AND ai_feedback_rating BETWEEN 1 AND 5
            );
    END IF;
END $$;;

CREATE INDEX IF NOT EXISTS idx_mock_interview_feedbacks_session
    ON mock_interview_feedbacks(session_id);;

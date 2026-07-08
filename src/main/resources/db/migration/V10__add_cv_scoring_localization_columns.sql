ALTER TABLE cv_scoring_sessions
    ADD COLUMN IF NOT EXISTS detected_language VARCHAR(16);

ALTER TABLE cv_scoring_details
    ADD COLUMN IF NOT EXISTS language_code VARCHAR(16);

ALTER TABLE cv_scoring_feedbacks
    ADD COLUMN IF NOT EXISTS language_code VARCHAR(16);

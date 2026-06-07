-- =========================================================
-- V8: Update mock_interview_feedback schema
-- =========================================================
-- Reason: Bổ sung status enum và soft delete flag cho bảng
-- mock_interview_feedback.
-- =========================================================

ALTER TABLE mock_interview_feedback
    ADD COLUMN IF NOT EXISTS status VARCHAR(20),
    ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT FALSE;;

UPDATE mock_interview_feedback
SET status = COALESCE(status, 'NEUTRAL')
WHERE status IS NULL;;

ALTER TABLE mock_interview_feedback
    ALTER COLUMN status SET NOT NULL;;

ALTER TABLE mock_interview_feedback
    DROP CONSTRAINT IF EXISTS chk_mock_interview_feedback_status;;

ALTER TABLE mock_interview_feedback
    ADD CONSTRAINT chk_mock_interview_feedback_status
    CHECK (status IN ('POSITIVE', 'NEUTRAL', 'NEGATIVE'));;

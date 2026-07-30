ALTER TABLE cv_scoring_sessions
    ADD COLUMN IF NOT EXISTS job_description TEXT;;

ALTER TABLE cv_scoring_sessions
    ADD COLUMN IF NOT EXISTS analysis_json TEXT;;

ALTER TABLE cv_scoring_sessions
    ADD COLUMN IF NOT EXISTS scoring_version INTEGER;;

UPDATE cv_scoring_sessions
SET scoring_version = 1
WHERE scoring_version IS NULL;;

ALTER TABLE cv_scoring_sessions
    ALTER COLUMN scoring_version SET DEFAULT 1;;

ALTER TABLE cv_scoring_sessions
    ALTER COLUMN scoring_version SET NOT NULL;;

ALTER TABLE cv_scoring_details
    ADD COLUMN IF NOT EXISTS max_score INTEGER;;

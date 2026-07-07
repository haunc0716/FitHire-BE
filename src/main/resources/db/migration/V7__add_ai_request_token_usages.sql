-- =========================================================
-- V7: Store token usage for each AI request
-- =========================================================

CREATE TABLE IF NOT EXISTS ai_request_token_usages (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    ai_usage_log_id UUID NOT NULL,
    user_id BIGINT,
    use_case VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    provider VARCHAR(32) NOT NULL,
    model VARCHAR(120),
    reference_id VARCHAR(120),
    http_status INTEGER,
    prompt_tokens INTEGER,
    completion_tokens INTEGER,
    total_tokens INTEGER,
    estimated_cost_usd NUMERIC(12, 6),
    latency_ms BIGINT
);;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'ai_request_token_usages'::regclass
          AND conname = 'fk_ai_request_token_usages_log'
    ) THEN
        ALTER TABLE ai_request_token_usages
            ADD CONSTRAINT fk_ai_request_token_usages_log
            FOREIGN KEY (ai_usage_log_id) REFERENCES ai_usage_logs(id);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'ai_request_token_usages'::regclass
          AND conname = 'ai_request_token_usages_use_case_check'
    ) THEN
        ALTER TABLE ai_request_token_usages
            ADD CONSTRAINT ai_request_token_usages_use_case_check
            CHECK (use_case IN (
                'CV_SCORING',
                'CV_DOMAIN_DETECTION',
                'CV_PARSE',
                'MOCK_INTERVIEW_JD_VALIDATION',
                'MOCK_INTERVIEW_QUESTION',
                'MOCK_INTERVIEW_EVALUATION',
                'MOCK_INTERVIEW_FINAL_REPORT'
            ));
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'ai_request_token_usages'::regclass
          AND conname = 'ai_request_token_usages_status_check'
    ) THEN
        ALTER TABLE ai_request_token_usages
            ADD CONSTRAINT ai_request_token_usages_status_check
            CHECK (status IN ('SUCCESS', 'FAILED'));
    END IF;
END $$;;

CREATE INDEX IF NOT EXISTS idx_ai_request_token_usages_user
    ON ai_request_token_usages(user_id);;

CREATE INDEX IF NOT EXISTS idx_ai_request_token_usages_use_case
    ON ai_request_token_usages(use_case);;

CREATE INDEX IF NOT EXISTS idx_ai_request_token_usages_reference
    ON ai_request_token_usages(reference_id);;

CREATE INDEX IF NOT EXISTS idx_ai_request_token_usages_created_at
    ON ai_request_token_usages(created_at);;

INSERT INTO ai_request_token_usages (
    id,
    created_at,
    updated_at,
    ai_usage_log_id,
    user_id,
    use_case,
    status,
    provider,
    model,
    reference_id,
    http_status,
    prompt_tokens,
    completion_tokens,
    total_tokens,
    estimated_cost_usd,
    latency_ms
)
SELECT
    l.id,
    l.created_at,
    l.updated_at,
    l.id,
    l.user_id,
    l.use_case,
    l.status,
    l.provider,
    l.model,
    l.reference_id,
    l.http_status,
    l.prompt_tokens,
    l.completion_tokens,
    l.total_tokens,
    l.estimated_cost_usd,
    l.latency_ms
FROM ai_usage_logs l
WHERE NOT EXISTS (
    SELECT 1
    FROM ai_request_token_usages t
    WHERE t.ai_usage_log_id = l.id
);;

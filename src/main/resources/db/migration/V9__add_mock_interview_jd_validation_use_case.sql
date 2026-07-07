-- =========================================================
-- V9: Add MOCK_INTERVIEW_JD_VALIDATION to AI use case checks
-- =========================================================

ALTER TABLE ai_usage_logs DROP CONSTRAINT IF EXISTS ai_usage_logs_use_case_check;;

ALTER TABLE ai_usage_logs
    ADD CONSTRAINT ai_usage_logs_use_case_check
    CHECK (use_case IN (
        'CV_SCORING',
        'CV_DOMAIN_DETECTION',
        'CV_PARSE',
        'MOCK_INTERVIEW_JD_VALIDATION',
        'MOCK_INTERVIEW_QUESTION',
        'MOCK_INTERVIEW_EVALUATION',
        'MOCK_INTERVIEW_FINAL_REPORT'
    ));;

ALTER TABLE ai_request_token_usages DROP CONSTRAINT IF EXISTS ai_request_token_usages_use_case_check;;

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
    ));;

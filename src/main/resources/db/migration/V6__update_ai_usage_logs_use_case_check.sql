-- =========================================================
-- V6: Update ai_usage_logs_use_case_check constraint
-- =========================================================
-- Reason: Bảng ai_usage_logs được Hibernate auto-create với
--   ddl-auto=update. Khi enum AiUseCase được bổ sung thêm các
--   giá trị (CV_DOMAIN_DETECTION, CV_PARSE, MOCK_INTERVIEW_*),
--   Hibernate KHÔNG tự cập nhật lại check constraint đã sinh
--   ra trước đó. Hệ quả là insert log với use_case mới bị
--   reject bởi CHECK constraint, gây lỗi 500 khi chấm CV.
--
-- Migration này:
--   1. Drop mọi check constraint cũ trên cột use_case (nếu có).
--   2. Tạo lại check constraint với đầy đủ các giá trị enum
--      hiện tại của AiUseCase.
-- =========================================================

ALTER TABLE ai_usage_logs DROP CONSTRAINT IF EXISTS ai_usage_logs_use_case_check;;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'ai_usage_logs'::regclass
          AND contype = 'c'
          AND conname <> 'ai_usage_logs_use_case_check'
          AND pg_get_constraintdef(oid) ILIKE '%use_case%'
    ) THEN
        EXECUTE (
            SELECT string_agg(
                format('ALTER TABLE ai_usage_logs DROP CONSTRAINT IF EXISTS %I', conname),
                '; '
            )
            FROM pg_constraint
            WHERE conrelid = 'ai_usage_logs'::regclass
              AND contype = 'c'
              AND conname <> 'ai_usage_logs_use_case_check'
              AND pg_get_constraintdef(oid) ILIKE '%use_case%'
        );
    END IF;
END $$;;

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

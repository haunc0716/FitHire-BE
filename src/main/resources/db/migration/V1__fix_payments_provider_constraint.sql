ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_provider_check;;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'payments'::regclass
          AND contype = 'c'
          AND conname <> 'payments_provider_check'
          AND pg_get_constraintdef(oid) ILIKE '%provider%'
    ) THEN
        EXECUTE (
            SELECT string_agg(
                format('ALTER TABLE payments DROP CONSTRAINT IF EXISTS %I', conname),
                '; '
            )
            FROM pg_constraint
            WHERE conrelid = 'payments'::regclass
              AND contype = 'c'
              AND conname <> 'payments_provider_check'
              AND pg_get_constraintdef(oid) ILIKE '%provider%'
        );
    END IF;
END $$;;

ALTER TABLE payments
    ADD CONSTRAINT payments_provider_check
    CHECK (provider IN ('MANUAL', 'TEST', 'VNPAY', 'MOMO', 'STRIPE', 'PAYOS'));;

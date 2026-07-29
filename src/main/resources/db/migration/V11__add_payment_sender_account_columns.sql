ALTER TABLE payments
    ADD COLUMN IF NOT EXISTS sender_account_number VARCHAR(50),
    ADD COLUMN IF NOT EXISTS sender_account_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS sender_bank_name VARCHAR(100);;

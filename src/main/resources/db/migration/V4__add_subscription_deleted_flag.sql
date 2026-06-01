DO $$ 
BEGIN 
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='subscriptions' AND column_name='is_deleted') THEN
        ALTER TABLE subscriptions ADD COLUMN is_deleted BOOLEAN;
        UPDATE subscriptions SET is_deleted = FALSE;
        ALTER TABLE subscriptions ALTER COLUMN is_deleted SET NOT NULL;
        ALTER TABLE subscriptions ALTER COLUMN is_deleted SET DEFAULT FALSE;
    END IF;
END $$;;

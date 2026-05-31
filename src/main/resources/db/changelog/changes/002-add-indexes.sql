-- liquibase formatted sql

-- changeset wallet-service:2
CREATE INDEX IF NOT EXISTS idx_wallets_updated_at ON wallets(updated_at);

-- Insert some test wallets
INSERT INTO wallets (wallet_id, balance, version, created_at, updated_at)
VALUES
    ('123e4567-e89b-12d3-a456-426614174000', 1000.0000, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('123e4567-e89b-12d3-a456-426614174001', 500.0000, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('123e4567-e89b-12d3-a456-426614174002', 0.0000, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
    ON CONFLICT (wallet_id) DO NOTHING;

-- rollback DROP INDEX IF EXISTS idx_wallets_updated_at;
-- liquibase formatted sql

-- changeset wallet-service:1
CREATE TABLE IF NOT EXISTS wallets (
                                       wallet_id UUID PRIMARY KEY,
                                       balance DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
    );

CREATE INDEX idx_wallets_balance ON wallets(balance);

-- rollback DROP TABLE IF EXISTS wallets;
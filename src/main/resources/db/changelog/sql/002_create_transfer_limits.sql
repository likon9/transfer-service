CREATE TABLE transfer_limits(
                                account_id         UUID PRIMARY KEY NOT NULL,
                                per_transfer_limit NUMERIC(19,4) NOT NULL CHECK (per_transfer_limit > 0),
                                daily_limit        NUMERIC(19,4) NOT NULL,
                                updated_at         TIMESTAMP WITH TIME ZONE NOT NULL,
                                CONSTRAINT chk_transfer_limits_daily_ge_per_transfer
                                    CHECK (daily_limit >= per_transfer_limit)
);
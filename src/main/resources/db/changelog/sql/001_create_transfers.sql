CREATE TABLE transfers(
                          transfer_id     UUID PRIMARY KEY NOT NULL,
                          from_account_id UUID NOT NULL,
                          to_account_id   UUID NOT NULL,
                          amount          NUMERIC(19,4) NOT NULL CHECK (amount > 0),
                          fee             NUMERIC(19,4) NOT NULL,
                          currency        VARCHAR(3) NOT NULL,
                          status          VARCHAR(16) NOT NULL,
                          failure_code    VARCHAR(64) NULL,
                          failure_reason  VARCHAR(255) NULL,
                          description     VARCHAR(140) NULL,
                          idempotency_key VARCHAR(64) UNIQUE NOT NULL,
                          request_hash    VARCHAR(64) NOT NULL,
                          created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
                          updated_at      TIMESTAMP WITH TIME ZONE NOT NULL
);
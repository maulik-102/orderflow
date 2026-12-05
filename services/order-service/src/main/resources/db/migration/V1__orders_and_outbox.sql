CREATE TABLE IF NOT EXISTS orders (
    id uuid PRIMARY KEY,
    customer_id varchar(255) NOT NULL,
    idempotency_key varchar(128),
    request_hash varchar(64),
    status varchar(32) NOT NULL,
    rejection_reason varchar(500),
    total numeric(10, 2) NOT NULL,
    created_at timestamptz,
    updated_at timestamptz,
    version bigint NOT NULL DEFAULT 0
);

ALTER TABLE orders ADD COLUMN IF NOT EXISTS idempotency_key varchar(128);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS request_hash varchar(64);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS rejection_reason varchar(500);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;

DO $$
DECLARE
    status_data_type text;
BEGIN
    SELECT data_type INTO status_data_type
    FROM information_schema.columns
    WHERE table_schema = current_schema() AND table_name = 'orders' AND column_name = 'status';

    IF status_data_type IN ('smallint', 'integer', 'bigint') THEN
        ALTER TABLE orders ALTER COLUMN status TYPE varchar(32) USING
            CASE status::integer
                WHEN 0 THEN 'PENDING'
                WHEN 1 THEN 'STOCK_RESERVED'
                WHEN 2 THEN 'CONFIRMED'
                WHEN 3 THEN 'REJECTED'
                WHEN 4 THEN 'CANCELLED'
                WHEN 5 THEN 'TIMED_OUT'
                ELSE 'PENDING'
            END;
    END IF;
END $$;

UPDATE orders SET idempotency_key = 'legacy-' || id::text WHERE idempotency_key IS NULL;
UPDATE orders SET request_hash = repeat('0', 64) WHERE request_hash IS NULL;
ALTER TABLE orders ALTER COLUMN idempotency_key SET NOT NULL;
ALTER TABLE orders ALTER COLUMN request_hash SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_orders_idempotency_key') THEN
        ALTER TABLE orders ADD CONSTRAINT uk_orders_idempotency_key UNIQUE (idempotency_key);
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS order_items (
    id uuid PRIMARY KEY,
    item_id varchar(255) NOT NULL,
    item_name varchar(255) NOT NULL,
    unit_price numeric(10, 2) NOT NULL,
    quantity integer NOT NULL CHECK (quantity > 0),
    orders_id uuid NOT NULL REFERENCES orders(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS outbox_events (
    id uuid PRIMARY KEY,
    topic varchar(200) NOT NULL,
    message_key varchar(100) NOT NULL,
    payload text NOT NULL,
    created_at timestamptz NOT NULL,
    published_at timestamptz,
    claim_token uuid,
    claimed_until timestamptz
);

CREATE INDEX IF NOT EXISTS ix_order_outbox_pending
    ON outbox_events (created_at) WHERE published_at IS NULL;

CREATE TABLE IF NOT EXISTS processed_messages (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL,
    consumer_name varchar(100) NOT NULL,
    CONSTRAINT uk_processed_message_consumer UNIQUE (event_id, consumer_name)
);

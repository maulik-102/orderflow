CREATE TABLE IF NOT EXISTS inventory_stock (
    sku varchar(128) PRIMARY KEY,
    available integer NOT NULL CHECK (available >= 0),
    reserved integer NOT NULL CHECK (reserved >= 0),
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS stock_reservations (
    order_id uuid PRIMARY KEY,
    status varchar(20) NOT NULL,
    rejection_reason varchar(500),
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS stock_reservation_lines (
    id uuid PRIMARY KEY,
    sku varchar(128) NOT NULL,
    quantity integer NOT NULL CHECK (quantity > 0),
    order_id uuid NOT NULL REFERENCES stock_reservations(order_id) ON DELETE CASCADE,
    CONSTRAINT uk_reservation_order_sku UNIQUE (order_id, sku)
);

CREATE INDEX IF NOT EXISTS ix_stock_reservations_expiry
    ON stock_reservations (expires_at) WHERE status = 'RESERVED';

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

CREATE INDEX IF NOT EXISTS ix_inventory_outbox_pending
    ON outbox_events (created_at) WHERE published_at IS NULL;

CREATE TABLE IF NOT EXISTS processed_messages (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL,
    consumer_name varchar(100) NOT NULL,
    CONSTRAINT uk_processed_message_consumer UNIQUE (event_id, consumer_name)
);

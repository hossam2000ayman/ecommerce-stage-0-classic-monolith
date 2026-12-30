-- What we sell. Changes rarely.
CREATE TABLE products (
    id         BIGINT         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       TEXT           NOT NULL CHECK (btrim(name) <> ''),
    price      NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now()
);

-- How many are left. Changes on every order, so it is a separate row that buyers can lock
-- without locking the product. The primary key is also the link: one row per product.
CREATE TABLE inventory (
    product_id BIGINT  PRIMARY KEY REFERENCES products (id),
    quantity   INTEGER NOT NULL CHECK (quantity >= 0)
);

-- PENDING only exists inside the checkout transaction; other transactions only ever see CONFIRMED.
CREATE TABLE orders (
    id             BIGINT         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_email TEXT           NOT NULL,
    status         TEXT           NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED')),
    total          NUMERIC(16, 2) NOT NULL CHECK (total >= 0),
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now()
);

-- unit_price is a copy taken at purchase time: later price changes must not rewrite old orders.
CREATE TABLE order_items (
    id         BIGINT         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id   BIGINT         NOT NULL REFERENCES orders (id),
    product_id BIGINT         NOT NULL REFERENCES products (id),
    quantity   INTEGER        NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0),
    UNIQUE (order_id, product_id)
);
-- The UNIQUE above already indexes order_id. Postgres does not index foreign keys by itself.
CREATE INDEX order_items_product_id_idx ON order_items (product_id);

-- Successful payments only: a declined payment rolls back with its order. UNIQUE = never paid twice.
CREATE TABLE payments (
    id                 BIGINT         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id           BIGINT         NOT NULL UNIQUE REFERENCES orders (id),
    amount             NUMERIC(16, 2) NOT NULL CHECK (amount >= 0),
    provider_reference TEXT           NOT NULL UNIQUE,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT now()
);

-- Slow work, inserted in the same transaction as the order and run later by a worker.
CREATE TABLE jobs (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type       TEXT        NOT NULL CHECK (type IN ('SEND_ORDER_CONFIRMATION')),
    order_id   BIGINT      NOT NULL REFERENCES orders (id),
    status     TEXT        NOT NULL DEFAULT 'PENDING'
                           CHECK (status IN ('PENDING', 'RUNNING', 'DONE', 'FAILED')),
    attempts   INTEGER     NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    run_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    locked_at  TIMESTAMPTZ,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (type, order_id),
    -- locked_at is how we spot a job whose worker died, so a RUNNING job must always have it.
    CHECK ((status = 'RUNNING') = (locked_at IS NOT NULL))
);
-- Partial index: the worker only searches unfinished jobs, and finished ones pile up.
CREATE INDEX jobs_unfinished_idx ON jobs (run_at) WHERE status IN ('PENDING', 'RUNNING');

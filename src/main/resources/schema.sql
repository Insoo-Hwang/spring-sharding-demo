CREATE TABLE IF NOT EXISTS orders (
    id      BIGINT PRIMARY KEY,
    user_id BIGINT,
    product VARCHAR(255)
);

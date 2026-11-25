CREATE TABLE payments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    provider VARCHAR(20) NOT NULL,
    provider_order_id VARCHAR(64) NOT NULL,
    payment_key VARCHAR(200) CHARACTER SET ascii COLLATE ascii_bin,
    amount BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    partial_cancelable BOOLEAN,
    authenticated_at DATETIME(6),
    last_confirm_requested_at DATETIME(6),
    approved_at DATETIME(6),
    failure_code VARCHAR(100),
    review_reason VARCHAR(200),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    CONSTRAINT uk_payments_provider_order UNIQUE (provider, provider_order_id),
    CONSTRAINT uk_payments_provider_key UNIQUE (provider, payment_key),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT chk_payments_amount CHECK ( amount > 0 ),
    INDEX idx_payments_status_requested (status, last_confirm_requested_at)
) ENGINE = InnoDB;
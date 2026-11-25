CREATE TABLE payment_cancels (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    amount BIGINT NOT NULL,
    reason VARCHAR(30) NOT NULL,
    reason_detail VARCHAR(200),
    idempotency_key VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    transaction_key VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin,
    failure_code VARCHAR(100),
    completed_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    CONSTRAINT uk_payment_cancels_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_payment_cancels_payment FOREIGN KEY (payment_id) REFERENCES payments(id),
    CONSTRAINT chk_payment_cancels_amount CHECK ( amount > 0 ),
    INDEX idx_payment_cancels_status_created (status, created_at)
) ENGINE = InnoDB;
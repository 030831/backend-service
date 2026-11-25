ALTER TABLE order_lines
    ADD COLUMN payment_cancel_id BIGINT NULL,
    ADD CONSTRAINT fk_order_lines_payment_cancel FOREIGN KEY (payment_cancel_id) REFERENCES payment_cancels(id);
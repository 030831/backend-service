ALTER TABLE payments
    ADD COLUMN requested_payment_key VARCHAR(200) CHARACTER SET ascii COLLATE ascii_bin NULL;
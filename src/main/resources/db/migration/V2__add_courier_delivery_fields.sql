ALTER TABLE foodie_order
    ADD COLUMN courier_tracking_id VARCHAR(64) UNIQUE,
    ADD COLUMN courier_status VARCHAR(32),
    ADD COLUMN courier_estimated_minutes INTEGER;
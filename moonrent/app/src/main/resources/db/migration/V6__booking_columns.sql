ALTER TABLE rental_request
  ADD COLUMN car_id      uuid REFERENCES car (id),
  ADD COLUMN start_date  date,
  ADD COLUMN end_date    date,
  ADD COLUMN total_price numeric(12, 2),
  ADD COLUMN child_seat  boolean NOT NULL DEFAULT false,
  ADD COLUMN gps         boolean NOT NULL DEFAULT false;

ALTER TABLE rental_request
  ADD CONSTRAINT rental_request_period_valid
    CHECK ((start_date IS NULL AND end_date IS NULL) OR end_date > start_date);

ALTER TABLE rental_request DROP CONSTRAINT rental_request_status_known;
ALTER TABLE rental_request ADD CONSTRAINT rental_request_status_known
  CHECK (status IN ('REQUESTED', 'APPROVED', 'RENTED', 'REJECTED', 'CANCELLED'));

CREATE INDEX rental_request_car_idx ON rental_request (car_id, start_date, end_date);

CREATE SCHEMA app;

CREATE TYPE app.status AS ENUM ('NEW', 'DONE');

CREATE SEQUENCE app.order_seq START 100 INCREMENT 5;

CREATE TABLE app.customers (
    id integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email text NOT NULL,
    age integer CONSTRAINT age_positive CHECK (age > 0),
    CONSTRAINT customers_email_key UNIQUE (email)
);
COMMENT ON TABLE app.customers IS 'People who buy';
COMMENT ON COLUMN app.customers.email IS 'Login e-mail';

CREATE TABLE app.orders (
    id integer PRIMARY KEY,
    customer_id integer NOT NULL REFERENCES app.customers (id) ON DELETE CASCADE,
    note text,
    state app.status NOT NULL DEFAULT 'NEW',
    deleted boolean NOT NULL DEFAULT false,
    total numeric(10, 2)
);

CREATE INDEX orders_cover_idx ON app.orders (customer_id) INCLUDE (note);
CREATE INDEX orders_partial_idx ON app.orders (customer_id DESC) WHERE deleted = false;
CREATE INDEX orders_expr_idx ON app.orders (lower(note));

CREATE VIEW app.open_orders AS SELECT id, customer_id FROM app.orders WHERE state = 'NEW';
COMMENT ON VIEW app.open_orders IS 'Orders not finished';

CREATE FUNCTION app.add(a integer, b integer) RETURNS integer LANGUAGE sql IMMUTABLE AS $$ SELECT a + b $$;
CREATE FUNCTION app.add(a numeric, b numeric) RETURNS numeric LANGUAGE sql AS $$ SELECT a + b $$;
CREATE PROCEDURE app.noop() LANGUAGE sql AS $$ SELECT 1 $$;

CREATE FUNCTION app.touch() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RETURN NULL; END $$;
CREATE TRIGGER orders_audit AFTER INSERT OR DELETE ON app.orders FOR EACH ROW EXECUTE FUNCTION app.touch();
COMMENT ON TRIGGER orders_audit ON app.orders IS 'Audit trail';

CREATE EXTENSION pg_trgm SCHEMA app;
ALTER TABLE app.customers ADD COLUMN tags text[];
CREATE FUNCTION app.pairs(keys text[]) RETURNS TABLE(k text, "Value" integer) LANGUAGE sql AS $$ SELECT unnest(keys), 1 $$;
CREATE MATERIALIZED VIEW app.order_totals AS SELECT customer_id, sum(total) AS total FROM app.orders GROUP BY customer_id;

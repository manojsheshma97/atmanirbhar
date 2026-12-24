CREATE TABLE users (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    phone       text NOT NULL UNIQUE,
    name        text,
    created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE login_codes (
    phone       text PRIMARY KEY,
    code_hash   text NOT NULL,
    attempts    int NOT NULL DEFAULT 0,
    expires_at  timestamptz NOT NULL,
    sent_at     timestamptz NOT NULL DEFAULT now(),
    day         date NOT NULL DEFAULT current_date,
    sent_today  int NOT NULL DEFAULT 1
);

CREATE TABLE sessions (
    token_hash  text PRIMARY KEY,
    user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expires_at  timestamptz NOT NULL
);

CREATE TABLE photos (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id    uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    jpeg        bytea NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE listings (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id      uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    kind          text NOT NULL CHECK (kind IN ('JOB', 'PRODUCT', 'SERVICE')),
    title         text NOT NULL,
    description   text NOT NULL,
    category      text NOT NULL,
    city          text NOT NULL,
    locality      text NOT NULL DEFAULT '',
    price         int NOT NULL CHECK (price BETWEEN 1 AND 10000000), -- whole rupees
    unit          text NOT NULL CHECK (unit IN ('HOUR', 'DAY', 'MONTH', 'PIECE', 'KG', 'WORK')),
    photo_id      uuid UNIQUE REFERENCES photos (id),
    search_text   text NOT NULL,
    status        text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'LIVE', 'REJECTED', 'CLOSED')),
    reject_reason text,
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX listings_by_status ON listings (status, created_at DESC);
CREATE INDEX listings_by_owner ON listings (owner_id, created_at DESC);

-- A job application, or a buyer asking about a product or service.
CREATE TABLE requests (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id  uuid NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    sender_id   uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    message     text NOT NULL DEFAULT '',
    status      text NOT NULL DEFAULT 'SENT' CHECK (status IN ('SENT', 'ACCEPTED', 'DECLINED')),
    created_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (listing_id, sender_id)
);
CREATE INDEX requests_by_sender ON requests (sender_id, created_at DESC);

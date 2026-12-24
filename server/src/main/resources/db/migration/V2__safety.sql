-- Goes up with every edit, so an admin can only approve the version they read.
ALTER TABLE listings ADD COLUMN version int NOT NULL DEFAULT 1;

CREATE TABLE reports (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id  uuid NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    reporter_id uuid REFERENCES users (id) ON DELETE SET NULL, -- a report outlives the reporter's account
    reason      text NOT NULL CHECK (reason IN ('MONEY', 'FAKE', 'WRONG', 'UNSAFE', 'OTHER')),
    resolved    boolean NOT NULL DEFAULT false,
    created_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (listing_id, reporter_id)
);
CREATE INDEX reports_open ON reports (listing_id) WHERE NOT resolved;

-- How often each person or internet address has done something lately. Cleared after a day.
CREATE TABLE usage_counts (
    key          text PRIMARY KEY,
    window_start timestamptz NOT NULL DEFAULT now(),
    used         int NOT NULL DEFAULT 1
);

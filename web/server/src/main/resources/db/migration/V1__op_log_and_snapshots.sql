-- The op log and snapshots (design docs/design/web-platform.md, D7; issue #746).

-- One row per network. Appends lock this row, so ops on one network are written one at a time.
CREATE TABLE network (
    id         TEXT        PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- The append-only op log. Versions start at 1 and have no gaps (checked on append).
-- args and result are JSON text, kept as sent: TEXT rather than JSONB, which reorders keys.
CREATE TABLE op (
    network_id   TEXT        NOT NULL REFERENCES network (id),
    version      BIGINT      NOT NULL CHECK (version > 0),
    author       TEXT        NOT NULL,
    client_op_id TEXT        NOT NULL,
    base_version BIGINT      NOT NULL,
    action       TEXT        NOT NULL,
    args         TEXT,
    result       TEXT,
    created_at   TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (network_id, version),
    UNIQUE (network_id, author, client_op_id)
);

-- A network's whole state at a version. Loading takes the latest one and replays the ops after it.
CREATE TABLE snapshot (
    network_id TEXT        NOT NULL REFERENCES network (id),
    version    BIGINT      NOT NULL CHECK (version >= 0),
    format     TEXT        NOT NULL,
    content    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (network_id, version)
);

# How the web server stores networks

The web server keeps no network as a file. Each network is an **append-only log of ops** in
PostgreSQL, with **snapshots** every few ops so that loading stays fast. Without the `postgres`
profile the same log lives in memory and is lost when the server stops (the default for a single-user
run). This page is the storage format; the reasoning is decision D7 in
[the web platform design](../design/web-platform.md).

## Tables (Flyway migrations `V1`, `V2`)

| Table | One row is | Notes |
|---|---|---|
| `network` | a network | `id` (text, the network's id), `created_at`, `deleted_at` (soft delete, `NULL` when live), `owner_hash` (SHA-256 of the owner token, never the token). |
| `op` | one accepted op | Primary key `(network_id, version)`. Versions start at 1 and have no gaps; the append checks it. `UNIQUE (network_id, author, client_op_id)` makes a resent op idempotent. |
| `snapshot` | a network's whole state at a version | Primary key `(network_id, version)`; `format` names how `content` is encoded. |

The `op` columns are `version`, `author`, `client_op_id`, `base_version` (the version the client saw),
`action` (an action-layer name such as `add_node`), `args` and `result` (JSON text, kept as sent:
`TEXT`, not `JSONB`, which reorders keys), and `created_at`. Rows are inserted and never updated or
deleted while the network lives. Appends lock the network's row, so ops on one network are written one
at a time. Deleting a network (guarded by its owner token, [see the limits](web-limits.md)) sets
`deleted_at`; the purge removes the rows after the retention time (7 days by default).

Migration `V3` adds Spring Session's tables for sign-in (`unbbayes.web.auth.mode=on`; empty when it is
`off`). They hold login sessions, not networks; see [the login design](../design/web-login.md).

Migration `V12` adds two columns to `network` for [copies of gallery models](../design/web-gallery.md) (#1339):
`from_gallery` (the version copied, such as `asia@1`, else `NULL`) and `kept_from` (when an untouched copy was last handed
back, which starts a guest's days again). The models themselves are not in the database: they are in the server's jar, listed
in `gallery/models.json`. A version that has been released is never removed or changed. A version of the server before the
gallery opens a copy, and shows the file's name of the network instead of the model's.

## Snapshots

Every `unbbayes.web.snapshot-every` accepted ops (a version that is a multiple of it; `0` for never)
the service stores a snapshot. The current `format` is `net+evidence/3`: a JSON object holding the
network in the desktop `.net` format, plus what `.net` does not keep: the order of each node's parents, its exact
position, and the evidence in the order it was entered. Snapshots in `net+evidence/2`, which had only the network and
its evidence, still load. A snapshot is stored only if loading it back
gives the same network; when it does not (`does not survive a snapshot` in the log), the service skips
it and that network loads from more of its log. Snapshots are a cache: deleting all of them loses
nothing.

## Loading and restart

To load a network the service takes the latest snapshot, reads the ops after that version, and
replays them through the action layer. A snapshot that does not load falls back to the whole log. On
a restart nothing is kept in memory, so the first request for a network does this. The order of a
node's children and of the edge list may differ between a live network and one loaded from a snapshot
(the `.net` file lists them in its own order); nothing else may differ.

## What guards it

- `PostgresRestartTest` (needs Docker): two Spring runs share one database; the second has the same
  ops, version and posteriors.
- `OpLogContract` and `SnapshotStoreContract` run against the in-memory and PostgreSQL stores.
- `NetworkServiceReplayPropertyTest`: for 25 seeded random edit histories and snapshot intervals
  1, 2, 3 and 7, a restart from a snapshot and a replay of the whole log both equal the live state,
  and replaying twice gives the same state. It also checks that every history has the snapshot that was due: a
  missing one would turn the restart into a second full replay (#2953).

## Changing the format

Add a migration with the next free version number, never edit an applied one. A migration [only adds](web-hosting.md#a-migration-only-adds). A new snapshot `format` must still load the old
ones, or the old ones must be left to fall back to the log. The ops themselves are the source of
truth, so an op's action name and arguments are part of the format: they follow the action layer's
schema version.

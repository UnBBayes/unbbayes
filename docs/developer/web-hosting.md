# Hosting the public web copy

This page is the runbook for the hosted copy, <https://web.unbbayes.org> (#1266): Cloud Run for the
service and Neon for PostgreSQL. **Only releases are deployed.** A fix that can't wait, for example a
security fix, gets a new release (or release candidate) first, built by
[`web-release.yml`](web-release.md), and that release is what is deployed.

Deploying needs Rommel's go and his Google Cloud login. Agents prepare the steps and the checks and
don't run them.

## Settings a hosted server must have

The public copy has no sign-in, so a network is as private as its id.

| Environment variable | Value | Why |
|---|---|---|
| `UNBBAYES_WEB_LIST_NETWORKS` | `gallery` | The list shows only example copies nobody edited, not users' networks (#1332). The default, `all`, is for your own computer. |
| `UNBBAYES_WEB_ALLOW_DELETE` | `false` | Nobody may delete others' networks (#1261). |
| `UNBBAYES_WEB_ANALYTICS_GOATCOUNTER` | `https://unbbayes-web.goatcounter.com/count` | Counts visits, and only on this copy (#1398); see [Visit counting](../../web/README.md#visit-counting-off-by-default). Leave it out to turn counting off. |
| `UNBBAYES_WEB_ALLOW_REMOTE`, `UNBBAYES_WEB_TRUST_PROXY` | `true` | Listens beyond localhost, and per-client limits use the proxy's `X-Forwarded-For` (#1263). |

The rest (database URL, the `unbbayes-db-password` secret reference, `max-instances 1`, timeout and
session affinity) stays as on the running revision. Never read, print or change the secret.

## Deploy a release

Project `unbbayes`, region `us-east4`, service `unbbayes-web`, images in
`us-east4-docker.pkg.dev/unbbayes/unbbayes/unbbayes-web`.

1. **Pick the release** and its tag, for example `web-v1.0.0-rc2`, and note the tagged commit's short SHA.
2. **Build the image** from that commit (Docker isn't needed locally; use Cloud Build) and push it to the
   repository above, tagged with the short SHA.
3. **Look at the running revision** and keep what it has:
   `gcloud run services describe unbbayes-web --region us-east4 --project unbbayes --format export`.
4. **Deploy a new revision** with the new image. Keep every flag and variable of the running revision, and
   add or change only what this release needs (for rc2: `UNBBAYES_WEB_LIST_NETWORKS=gallery`):
   `gcloud run deploy unbbayes-web --image <image>:<sha> --update-env-vars UNBBAYES_WEB_LIST_NETWORKS=gallery ...`.
   `--update-env-vars` leaves the other variables alone.
5. **Verify** against <https://web.unbbayes.org>:
   - `GET /actuator/health` answers `UP`;
   - `GET /api/networks` lists no users' networks (only example copies, or nothing);
   - the start page loads and lists the networks this browser opened;
   - a network opened by its link (`/?network=<id>`) still opens, including one made before the deploy.
6. **Record it** on the release's tracking issue: the revision name, the image tag and the results.

## Roll back

Send traffic back to the previous revision:
`gcloud run services update-traffic unbbayes-web --region us-east4 --project unbbayes --to-revisions <previous>=100`.
Networks live in Neon, so a rollback loses nothing. (The older version lists every network again: roll back
only if the new revision is broken.)

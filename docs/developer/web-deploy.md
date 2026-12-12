# Deploying a release to the public web copy

This page is the runbook for putting a **release** on <https://web.unbbayes.org> (Cloud Run, with the
networks in Neon). **Only releases are deployed.** A fix that can't wait, for example a security fix,
gets a new release (or release candidate) first, built by `web-release.yml` (see [web-release.md](web-release.md)),
and that release is what is deployed.

**Which page wins.** The one-time setup of the Google Cloud project, Neon and the secret, the first deploy
(`deploy/cloudrun/deploy.sh`, which applies `deploy/cloudrun/service.yaml`) and the table of settings and
their reasons are in `docs/developer/web-hosting.md`, which arrives with pull request #1270 and wins for all
of that. This page covers only what changes **per release**: build the image from the tag and move the running
service to it, changing nothing else. If the two ever disagree about a setting, `service.yaml` wins.

Deploying needs Rommel's go and his Google Cloud login. Agents prepare the steps and the checks and don't
run them. Nothing below prints or changes the database password: it stays in Secret Manager as
`unbbayes-db-password`.

## What the running service has

Project `unbbayes`, region `us-east4`, service `unbbayes-web`, images in
`us-east4-docker.pkg.dev/unbbayes/unbbayes/unbbayes-web`. The running revision has these settings, and a
release deploy keeps all of them (`gcloud run deploy` keeps what you don't change):

| Setting | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE`, `SERVER_ADDRESS` | `postgres`, `0.0.0.0` |
| `UNBBAYES_WEB_ALLOW_REMOTE`, `UNBBAYES_WEB_TRUST_PROXY` | `true`, `true` |
| `UNBBAYES_WEB_ALLOW_DELETE` | `false` |
| `UNBBAYES_WEB_LIMITS_STORAGE_BYTES` | `400000000` |
| `UNBBAYES_WEB_LIST_NETWORKS` | `gallery` (**new in 1.0.0-rc2**, #1332: without it the list shows every network) |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` | unchanged from the current revision |
| `SPRING_DATASOURCE_PASSWORD` | secret `unbbayes-db-password`, version `latest` (unchanged) |
| instances, timeout, affinity | max instances 1 (**required for correctness**: never raise it), timeout 3600 s, session affinity on (unchanged) |

## Deploy a release

Replace `web-v1.0.0-rc2` with the release's tag.

1. **Look first.** Check the running revision has every row above, in particular
   `UNBBAYES_WEB_ALLOW_DELETE=false`, `UNBBAYES_WEB_ALLOW_REMOTE=true` and `UNBBAYES_WEB_TRUST_PROXY=true`.
   Don't paste the output anywhere: it holds the database URL.

    ```bash
    gcloud run services describe unbbayes-web --region us-east4 --project unbbayes --format export
    ```

2. **Build the image from the tag with Cloud Build** (Docker isn't needed locally). The image in
   `ghcr.io/unbbayes/unbbayes-web:<version>`, which the release workflow pushes, is for people running it
   themselves; Cloud Run uses its own Artifact Registry, so it is built again from the same tag with the same
   `web/Dockerfile`. From a clean checkout of the repository:

    ```bash
    git fetch --tags && git checkout web-v1.0.0-rc2
    IMAGE=us-east4-docker.pkg.dev/unbbayes/unbbayes/unbbayes-web:$(git rev-parse --short HEAD)
    printf 'steps:\n- name: gcr.io/cloud-builders/docker\n  args: [build, -f, web/Dockerfile, -t, "%s", .]\nimages: ["%s"]\n' \
      "$IMAGE" "$IMAGE" > /tmp/web-cloudbuild.yaml
    gcloud builds submit --project unbbayes --region us-east4 --config /tmp/web-cloudbuild.yaml .
    ```

3. **Deploy a new revision** that changes the image and the one variable this release adds. Nothing else is
   named, so nothing else changes:

    ```bash
    gcloud run deploy unbbayes-web --project unbbayes --region us-east4 --image "$IMAGE" \
      --update-env-vars UNBBAYES_WEB_LIST_NETWORKS=gallery
    ```

   If step 1 found a setting missing, add it to `--update-env-vars` (comma-separated), and say so on the
   release issue.

4. **Verify** against <https://web.unbbayes.org>:

    ```bash
    SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh https://web.unbbayes.org   # health, import Asia, a posterior
    curl -s https://web.unbbayes.org/actuator/health                                  # {"status":"UP"}
    curl -s 'https://web.unbbayes.org/api/networks?limit=50'                           # only example copies, or []
    ```

    - the start page loads and lists the networks this browser opened;
    - a network opened by its link (`/?network=<id>`) still opens, including one made before the deploy;
    - the revision still has every row of the table above (run step 1 again).

5. **Record it** on the release's tracking issue: the revision name, the image tag and the results.

## Roll back

Send traffic back to the previous revision (its name is in `gcloud run revisions list --service unbbayes-web
--region us-east4 --project unbbayes`):

```bash
gcloud run services update-traffic unbbayes-web --region us-east4 --project unbbayes --to-revisions <previous>=100
```

Networks live in Neon, so a rollback loses nothing. An older revision lists every network again: roll back only
if the new revision is broken.

## Operators of other public servers

The same setting applies to any server others can reach. A server running rc1 lists every network: tell its
operator to read the [security note](../project/security-web-network-list.md), upgrade and set
`UNBBAYES_WEB_LIST_NETWORKS=gallery`.

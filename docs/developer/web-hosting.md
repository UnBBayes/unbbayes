# Hosting the public web copy on Google Cloud Run and Neon

The public copy, <https://web.unbbayes.org>, runs as one container on **Google Cloud Run**, with its networks in
a free **Neon** PostgreSQL database. At light traffic this costs nothing. While it has no sign-in, anyone can use it, so read
[the safety limits](web-limits.md) first: they are what keeps a public server from being filled up or overloaded.
Nothing in this repository holds a password; the database password lives in Google Secret Manager.

**Only releases are deployed.** A fix that can't wait, for example a security fix, gets a new release (or release
candidate) first, built by `web-release.yml` (see [web-release.md](web-release.md)), and that release is what is
deployed. `deploy/cloudrun/deploy.sh` enforces it: it refuses to run unless HEAD is exactly a `web-v*` tag whose
GitHub release is published, and it has no override.

Deploying needs Rommel's go and his Google Cloud login. Agents prepare the steps and the checks and don't run them.

## Self-hosting: the files of Web 1.0.0

The [release page](https://github.com/UnBBayes/unbbayes/releases/tag/web-v1.0.0) has the two files for running your own copy,
and `SHA256SUMS.txt` with their checksums:

| File | What it is | SHA-256 |
|---|---|---|
| `unbbayes-web-1.0.0.jar` | the server and editor in one jar, `java -jar` | `2ac0e244a7a1e0f2b3713b66e2dfbec93652c6ad85af153bc6391da4f18d8e57` |
| `unbbayes-web-1.0.0-compose.zip` | `compose.yaml` pinned to the 1.0.0 image, plus a short README (EN and PT), for `docker compose up` | `da0a40dc013c8fd497922f41acff5b736fee6430ba423e766ad2a89f9e047918` |

Check a download with `shasum -a 256 unbbayes-web-1.0.0.jar` (macOS) or `sha256sum unbbayes-web-1.0.0.jar` (Linux)
and compare the result with the table. Both start on `127.0.0.1` only; see [the safety limits](web-limits.md).

**Apple-silicon Macs (M1 and later), Web 1.0.0 only:** the 1.0.0 container image is built for linux/amd64 only, so `docker compose up` from the release's compose zip stops with "no matching manifest for linux/arm64/v8". Add `platform: linux/amd64` under the service in `compose.yaml` (or pass `--platform linux/amd64` to `docker run`); Docker then runs it under emulation, a little slower. The jar runs natively. Web 1.1.0 and later publish one image for linux/amd64 and linux/arm64 (#2180), so this step is not needed there.

## What you need to do once (about 30 minutes)

1. **Neon.** Create an account at neon.tech, a project, and pick the region nearest to your Cloud Run region (the
   script's default region, `us-east4`, is next to AWS `us-east-1`). Copy the connection details: host, database,
   user and password. The JDBC URL is `jdbc:postgresql://HOST/DATABASE?sslmode=require` (Neon requires TLS).
2. **Google Cloud project.** Create a project and link a billing account. Then create a **budget alert of $1**
   (Billing → Budgets & alerts), so a surprise reaches you by email.
3. **Enable the services** (replace `PROJECT`):

    ```bash
    gcloud services enable run.googleapis.com artifactregistry.googleapis.com \
        secretmanager.googleapis.com cloudbuild.googleapis.com --project PROJECT
    gcloud artifacts repositories create unbbayes --repository-format=docker \
        --location=us-east4 --project PROJECT
    ```

4. **Store the database password** in Secret Manager. Type it at the prompt so it never enters your shell
   history or a file:

    ```bash
    read -rs DB_PASSWORD && printf %s "$DB_PASSWORD" | gcloud secrets create unbbayes-db-password \
        --data-file=- --project PROJECT
    ```

    Then let Cloud Run read it:

    ```bash
    gcloud secrets add-iam-policy-binding unbbayes-db-password --project PROJECT \
        --member="serviceAccount:$(gcloud projects describe PROJECT --format='value(projectNumber)')-compute@developer.gserviceaccount.com" \
        --role=roles/secretmanager.secretAccessor
    ```

5. **Create the gate copy's service account** (#2247). It gets no role, now or later: that is what keeps the
   [gate copy](#the-gate-copy) from reading the live database's password.

    ```bash
    gcloud iam service-accounts create unbbayes-web-gate --project PROJECT \
        --display-name="Gate copy of the web version: no roles"
    ```

6. **Create the sign-in apps and store their four secrets,** before sign-in is first tried: [Sign-in](#sign-in), below.
7. **Sign in the GitHub CLI** (`gh auth login`): the deploy script asks GitHub whether the tag's release is published.

The public copy already exists (project `unbbayes`, region `us-east4`, service `unbbayes-web`, images in
`us-east4-docker.pkg.dev/unbbayes/unbbayes/unbbayes-web`), so for a release you skip to the next section.

## How it is configured

`deploy/cloudrun/service.yaml` is the source of truth. A release deploy keeps all of it.

| Setting | Value | Why |
|---|---|---|
| `--max-instances` (`maxScale`) | 1 | one server, so two instances never edit the same network apart (**required for correctness**: never raise it) |
| `minScale` | 0 | scales to zero when idle, which keeps it in the free tier; the first visit after a pause takes a few seconds |
| request timeout | 3600 s | WebSockets last up to 60 minutes; the editor reconnects |
| memory / CPU | 1 GiB / 1 | the compile-cost cap (`compile-cells`) is sized for this |
| `containerConcurrency` | 200 | each open editor holds one place for as long as it is open. The server takes 180 editors (`connections`), so 20 places are left for pages and other requests. One internet connection can have 60 (`connections-per-address`), so three classes fit (#3592) |
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=55` | Java's share of the container's memory; without it Java takes a quarter (#3592) |
| `UNBBAYES_WEB_LIMITS_CONNECTIONS_PER_CLIENT` | `10` | open editors for each person (#3592) |
| session affinity | on | a returning client reaches the same instance |
| `SPRING_PROFILES_ACTIVE`, `SERVER_ADDRESS` | `postgres`, `0.0.0.0` | networks in Neon; listen inside the container |
| `UNBBAYES_WEB_ALLOW_REMOTE` | `true` | the server refuses to listen beyond this computer otherwise (#1263) |
| `UNBBAYES_WEB_EXPOSURE_ACK` | unset | the image and `compose.yaml` set it to `container`, which turns the "no sign-in" start-up warning into an info line because the port is published on `127.0.0.1` only. A public host sets it to empty (`UNBBAYES_WEB_EXPOSURE_ACK=`), so the warning stays (#2181) |
| `UNBBAYES_WEB_TRUST_PROXY` | `true` | the per-client limits use `X-Forwarded-For` from Cloud Run's proxy |
| `UNBBAYES_WEB_ALLOWED_ORIGINS` | `https://web.unbbayes.org` | the page's own origin may open the editing WebSocket. Behind Cloud Run the server sees http while the browser's origin is https, so without this every handshake is refused (403) and the editor stays on "Connecting…" (#1866) |
| `UNBBAYES_WEB_ALLOW_DELETE` | `with-sign-in` | off while sign-in is off: anyone could delete every network, and the start page hides Delete (#1261). On together with `UNBBAYES_WEB_AUTH_MODE=on`, when everyone can delete only their own (#3434). From Web 1.2.0: an older image doesn't start with this value, so `false` stays there |
| `UNBBAYES_WEB_LIST_NETWORKS` | `gallery` | with no sign-in a network is as private as its id: the list shows no visitor's network: `gallery` lists curated gallery models, and none exist yet, so it lists nothing and a browser's own networks come from its local storage (#1332 from Web 1.0.0-rc3; #1882 stopped listing unedited example copies) |
| `UNBBAYES_WEB_API_V1_ENABLED` | `false` | the REST API, `/api/v1`, goes on and off together with sign-in: without accounts anybody could use it, and API tokens work only there (#3696). `deploy.sh` writes it with every preview, and refuses to promote one that has it on without sign-in. On your own server it is on unless you turn it off |
| `UNBBAYES_WEB_ANALYTICS_GOATCOUNTER` | `https://unbbayes-web.goatcounter.com/count` | counts visits on this copy only (GoatCounter: it uses no cookies, a fixed page name, never a network's id; #1398, from Web 1.0.0-rc3; see [Visit counting](../../web/README.md#visit-counting-off-by-default)). Leave it out to turn counting off. The hosted copy is not cookie-free: Cloud Run's session affinity sets one technical cookie, `GAESA`, for 30 days |
| `UNBBAYES_WEB_LEARNING` | unset (off) | the learning actions `load_data`, `learn_network` and `fit_cpts` (the Learning plug-in, #1088) are offered only when this is `on` (also `true` or `1`; the system property `unbbayes.web.learning` does the same). Off by default so a build that bundles Learning does not give a public copy CPU-heavy learning nobody decided on (#2188). Before turning it on for a hosted copy, give it its own limits and a privacy note: uploaded data is the visitor's |
| `UNBBAYES_WEB_LIMITS_STORAGE_BYTES` | `400000000` | Neon's free plan holds 0.5 GB |
| `UNBBAYES_WEB_LIMITS_NETWORKS` | `3000` | networks on the server, everybody's together; the server's default is 200. The database sets this number, not memory: at 3000, each may take 133 KB on average before `STORAGE_BYTES` is reached (#4056) |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` | from `DATABASE_URL`, `DATABASE_USER` | the Neon connection; not kept in the repository |
| `SPRING_DATASOURCE_PASSWORD` | secret `unbbayes-db-password`, `latest` | never read, printed or changed by the scripts |
| `PORT` | set by Cloud Run | the server listens on it (default 8080) |
| probes | `/actuator/health/readiness`, `/liveness` | startup and liveness checks |

Flyway creates the tables on the first start. Networks live in Neon, so they survive scale-to-zero.

## Deploy a release

Replace `web-v1.0.0-rc3` with the release's tag. The release must be published first (the tag is pushed, the
workflow made the draft, Rommel published it).

1. **Look first.** Check the running revision has every setting of the table above, in particular
   `UNBBAYES_WEB_ALLOW_DELETE=with-sign-in` (`false` before Web 1.2.0), `UNBBAYES_WEB_ALLOW_REMOTE=true`, `UNBBAYES_WEB_TRUST_PROXY=true`. Don't paste
   the output anywhere: it holds the database URL.

    ```bash
    gcloud run services describe unbbayes-web --region us-east4 --project unbbayes --format export
    ```

2. **Run the gate's flows on a gate copy, then drop it:** [the gate copy](#the-gate-copy), below. It comes before the
   preview, because the preview starts on the live database and runs the release's new migrations there (#3303).

3. **Deploy from the tag, with no traffic first** (#1874). From a **clean checkout** of the release tag (the script
   refuses if `git status` shows modified or untracked files, because Cloud Build uploads the working tree):

    ```bash
    git clone --depth 1 --branch web-v1.2.0 https://github.com/UnBBayes/unbbayes.git && cd unbbayes
    PROJECT=unbbayes PREVIEW=v120 LIVE_DATABASE=1 deploy/cloudrun/deploy.sh
    ```

    **`LIVE_DATABASE=1` lets the new version start on the live database,** and its migrations change it at once, before any
    traffic. Set it only when all three are true (#3303): the version that is live now was tested on the new schema, Rommel
    has made a restore point, and Rommel's go names the change to the live database. Without it the script says which
    database it would use, and stops. [Before a preview with new migrations](#before-a-preview-with-new-migrations) says how.

    The script checks that HEAD is a published release's tag and prints `deploying release <tag>`. Then:
    - It uses the image the gate copy ran, or builds it if there is none, from `web/Dockerfile` with Cloud Build, with BuildKit on. The Dockerfile's
      `FROM --platform=$BUILDPLATFORM` needs BuildKit; the classic builder fails at step 1 with
      "failed to parse platform". The image is tagged with the short commit SHA, in Artifact Registry. The
      `ghcr.io/unbbayes/unbbayes-web` image that `web-release.yml` pushes is for people running it themselves,
      and Cloud Run can't pull it.
    - It deploys the image as a new revision with **0% traffic** under the Cloud Run tag `v120`, and prints that
      tag's URL (`https://v120---<service host>`). The revision copies the live one's settings, database
      included, so no database values are typed. Four come from the release's `service.yaml` instead, because they
      belong to the server's version: `containerConcurrency`, `JAVA_TOOL_OPTIONS`,
      `UNBBAYES_WEB_LIMITS_CONNECTIONS_PER_CLIENT` (#3592) and `UNBBAYES_WEB_LIMITS_NETWORKS` (#4056). It adds the tag URL to `UNBBAYES_WEB_ALLOWED_ORIGINS`; without
      that, the editor's WebSocket on the preview gets 403 (#1866). An earlier preview's settings don't come along, sign-in's
      included: Cloud Run would take them, so the script writes the live revision's out each time (#3557).

    The preview shares the production database, so it gets only the gate's flows that create nothing (PLAYBOOK §5).
    The others ran on the gate copy; the script warns if that still exists. At least 60 minutes after the preview, and after the go, move traffic:

    ```bash
    PROJECT=unbbayes PROMOTE=v120 deploy/cloudrun/deploy.sh
    ```

    It first checks that the tag serves the release you have checked out (#1874), uses the live database, and leaves sign-in
    and its end date as they are for visitors, unless the preview was made to turn sign-in on. Then it sends
    100% of traffic to the tag and prints the rollback line for the revision that had it. The promoted
    revision keeps the preview's URL among its allowed origins. That URL serves the same revision, so it opens
    nothing new.

    **After a switch, take away the tags of older revisions.** Keep the tag of the revision that now has the traffic, and
    keep the revisions: [Roll back](#roll-back) names a revision, so it needs no tag. List the tags, then remove the older ones:

    ```bash
    gcloud run services describe unbbayes-web --region us-east4 --project unbbayes --format='value(status.traffic)'
    gcloud run services update-traffic unbbayes-web --region us-east4 --project unbbayes --remove-tags v100,v110
    ```

    **Direct mode** is for the first deploy or a change to `service.yaml`: without `PREVIEW` or `PROMOTE`, the
    script needs the Neon URL and user (the running revision's; `describe` above shows them). It applies
    `service.yaml` and moves 100% of traffic at once. It needs `LIVE_DATABASE=1` too when that is the live database, and it
    refuses while sign-in is on, because `service.yaml` would turn it off:

    ```bash
    PROJECT=unbbayes DATABASE_URL='jdbc:postgresql://HOST/DATABASE?sslmode=require' \
    DATABASE_USER=USER deploy/cloudrun/deploy.sh
    ```

    **To see the commands first,** add `DRY_RUN=1` to any of these. It prints every `gcloud` command and runs none, needs no
    login, and has no address, password or secret in it, so its output can be pasted into an issue.

    **Only Web 1.2.0 and later:** the script refuses an older release, because the limits in
    `service.yaml` are for the new server (#3592). To go back to an older one, send the traffic to its own earlier revision
    ([Roll back](#roll-back)).

    Nothing is deployed if a check fails. Tests: `python3 -m unittest discover -s tools/ci -p 'test_deploy_*.py'` (stub
    `gcloud` and `gh`; nothing reaches the cloud).

4. **Verify** against <https://web.unbbayes.org>:

    ```bash
    SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh https://web.unbbayes.org   # health, import Asia, a posterior
    curl -s https://web.unbbayes.org/actuator/health                                  # {"status":"UP"}
    curl -s 'https://web.unbbayes.org/api/networks?limit=50'                           # [] on rc5 or later; example copies mean rc3 or rc4: upgrade (#1882)
    ```

    The first command also works with sign-in on: it then makes its network as a guest, which the server deletes after 7 days.

    - the start page loads and lists the networks this browser opened;
    - a network opened by its link (`/?network=<id>`) still opens, including one made before the deploy;
    - the revision still has every row of the table above (run step 1 again).

5. **Record it** on the release's tracking issue: the revision name, the image tag and the results.

## The gate copy

A release's gate creates networks, and the live copy never deletes any (#2154). So the gate runs on a throwaway copy
(#2247): a Cloud Run service of its own, `unbbayes-web-gate`, with the release's image and an empty PostgreSQL in the
same instance. Deleting the service deletes the database. Starting it creates a public server, so it needs Rommel's go,
like a deploy. The settings are in `deploy/cloudrun/service-gate.yaml`: the live copy's, with visit counting left out.

From the clean checkout of the release tag:

1. **Build the image and start the copy.** The second command prints the copy's address and the command that drops it.

    ```bash
    PROJECT=unbbayes BUILD=1 deploy/cloudrun/deploy.sh
    PROJECT=unbbayes GATE=1 deploy/cloudrun/deploy.sh
    ```

2. **Run the gate on it:** the browser flows (Actions, *Web preview browsers*, with the copy's address as `url` and
   `https://web.unbbayes.org` as `store_url`) and `webevidence --wide`. With `store_url`, the flows create their networks on the
   copy, and each browser's `store-count-<browser>.json` has the **live** server's number of networks before and after. The run
   fails if it grew. A visitor who makes a network in those minutes makes it grow too: run it again then.
3. **Drop it,** also when the gate failed:

    ```bash
    PROJECT=unbbayes GATE_DROP=1 deploy/cloudrun/deploy.sh
    ```

- **It can't reach the live database.** The script refuses to start it when `DATABASE_URL` or `DATABASE_USER` is set, or
  when its service account is missing. Its own database listens inside the instance only, with a new password each time.
- **Run the gate in one go.** Cloud Run may stop an instance about 15 minutes after the last visit, and the copy then
  starts again with an empty database. It is not for a soak test with pauses.
- **What it doesn't test:** Neon itself, and the migrations on the live data.
- **Cost:** nothing expected, inside the free tier; about $0.19 for a busy hour if that were used up (list prices of
  December 2026). When idle it scales to zero.
- **Memory:** in a local run of the browser flows the server used at most 314 MiB of its 1 GiB and the database 92 MiB
  of its 512 MiB.

## Before a preview with new migrations

A preview starts on the live database, and Flyway runs the new migrations at that start. The version that is live goes on serving
people on the changed database, and starts again on it after each idle time (#3303). Does the release have new ones? This prints them:

```bash
git diff --name-only --diff-filter=A web-v1.1.0 HEAD -- web/server/src/main/resources/db/migration
```

If it prints nothing, only the go is needed. Otherwise:

1. **Try both versions on one database,** with the image that is live and the one to come. It takes about three minutes, needs Docker, and uses an
   empty database that it deletes again. It ends with `The live version works on the new schema, and so does going back.`

    ```bash
    python3 tools/web/migration_trial.py --live ghcr.io/unbbayes/unbbayes-web:1.1.0 --next ghcr.io/unbbayes/unbbayes-web:1.2.0
    ```

2. **Ask for the go.** Rommel's go for such a preview says that it changes the live database, and names the migrations, for example "V3 to V9".
3. **Rommel makes the restore point,** right before the preview. No agent signs in to Neon or handles the database password. In the Neon console:
   the project, **Backup & restore**, turn on **Enhanced view** (without it the older page shows, which has no snapshots), **Create snapshot**. The free plan keeps one snapshot made by hand, so an older one has to go first. It has no end
   date (*Expires on: never*), and the console offers no field for one. So put the date in its name, for example `delete by 2027-01-01`, and
   write its time and that date on the release issue. Somebody deletes it by then, with Rommel's yes.
4. **Start the preview,** with `LIVE_DATABASE=1`.

**The free plan's history isn't enough by itself.** Neon can also go back to any moment of the last 6 hours, up to 1 GB of changes, but a fault may show
later than that. (Neon's pages on [plans](https://neon.com/docs/introduction/plans) and
[backup and restore](https://neon.com/docs/guides/backup-restore), read on 2026-12-24. Check them again: they change.)

### Going back to the restore point

**A preview that doesn't work is no reason to restore.** The migrations only added something, and the live version doesn't use it. Leave the
database as it is and don't promote. A restore is for data that was damaged, because **it also takes away everything that people did since the snapshot.**

1. **Take the preview's tag away,** so that nobody can start the new version, which would migrate again:

    ```bash
    gcloud run services update-traffic unbbayes-web --region us-east4 --project unbbayes --remove-tags v120
    ```

    If the new version has the traffic already, [roll back](#roll-back) first.
2. **Look before you replace.** In the Neon console, **Backup & restore** with **Enhanced view** on, at the snapshot: **Restore**, **Multi-step restore**. It makes a new branch and leaves the live one alone.
   Compare the two in the SQL Editor. If only a few networks are damaged, copying those back loses less.
3. **Wait until no server is running.** A running one has newer networks in memory and could write their next edits into the older database. Cloud Run stops it
   about 15 minutes after the last visit, and an open editor counts as a visit, so choose a quiet hour. In the Cloud Run console: `unbbayes-web`, **Metrics**,
   **Container instance count** is 0. Don't force it with `gcloud run services update`: that copies the **latest** revision, which is the preview's, and
   would run the migrations again.
4. **Restore,** at once after that. At the snapshot: **Restore**, **One-step restore**. Neon says that the connection string stays the same, so the service needs no new setting.
   Neon keeps the state from before as a branch with `(old)` in its name.
5. **Look at the metrics again.** If a server started between steps 3 and 4, it may still have newer networks in memory: ask people to close the editor, and
   wait until it has stopped. Then open a network that was there before.

Nobody has tried a restore on the live project yet.

### What a new version does by itself

With sign-in off, 1.2.0 has one timed job that changes stored data: a minute after each start, and then every hour, it removes for good the networks that were deleted more than 7 days ago
(`unbbayes.web.delete.retention`). 1.1.0 runs the same job with the same code, every minute, so a preview removes nothing that the live version would have kept.

| Job in 1.2.0 | How often | With sign-in off |
|---|---|---|
| Remove networks deleted more than 7 days ago | a minute after the start, then every hour | runs; in 1.1.0 every minute |
| Take networks that nobody uses out of memory | every minute | runs, as in 1.1.0; the database keeps them |
| Close editors whose share link or old link has ended | every minute | runs, but finds none; it changes no data |
| Delete guests' networks and unclaimed old ones, and ended links and tokens | together with the first one | doesn't exist |
| Delete ended sessions, and close their editors | together with the first one | doesn't exist |

**With sign-in on the fourth one deletes networks:** [check the end date](#turning-sign-in-on-check-the-end-date).

### A migration only adds

- It adds tables, columns, indexes or constraints that every row of the older version fits. A new column has a default or may be empty, because the older version goes on
  inserting rows without it.
- `MigrationsOnlyAddTest` knows the few forms that are always safe: a new table, a new column, an index. It fails on every other statement. It can't judge
  a `CHECK` or a unique constraint on a table that exists already, so those need an entry in the test's list, with the reason why the older version's rows fit.
- A new table or column that points to an older table says `ON DELETE CASCADE` or `SET NULL`. Otherwise the older version could no longer remove the row it points to.
- The version that is live must work on the new schema, and on what the new version wrote. The trial above tests both, and it is what makes a rollback possible.
- **Removing or renaming takes two releases.** The first one stops using the old name. The second removes it, once the first is live and
  nobody would go back further. That second migration needs an entry in the test's list too, with the issue's number.

## Roll back

Send traffic back to the previous revision (its name is in `gcloud run revisions list --service unbbayes-web
--region us-east4 --project unbbayes`):

```bash
gcloud run services update-traffic unbbayes-web --region us-east4 --project unbbayes --to-revisions <previous>=100
```

This goes back to the whole earlier revision, with its own settings. Don't put the earlier image into the present service: the
1.1.0 image doesn't start with `UNBBAYES_WEB_ALLOW_DELETE=with-sign-in` (#3447).

Networks live in Neon, so a rollback loses nothing. An older revision lists every network again: roll back only if
the new revision is broken.

**Once sign-in has been on** (`unbbayes.web.auth.mode=on`), never send traffic to a revision from before #2968. It does not
know that a network can be private, so anyone with the id could open and edit every private network. If sign-in has a
fault, turn it off instead: deploy the same revision with `UNBBAYES_WEB_AUTH_MODE=off` and `UNBBAYES_WEB_API_V1_ENABLED=false`. Networks from before accounts
keep working by their links, private networks answer "not found", and they are their owners' again when sign-in is back
on. So a revision with #2968 must have run in production with sign-in off before sign-in is first turned on: it is the one
to go back to.

## Sign-in

Sign-in needs one app at Google and one at GitHub. Rommel creates both and stores their four values, step by step in
[#1353](https://github.com/UnBBayes/unbbayes/issues/1353#issuecomment-8033465266); no agent sees a value. `deploy.sh` gives the
server references to them and asks Secret Manager only whether each has a value that can be used.

| Secret | Setting on Cloud Run |
|---|---|
| `unbbayes-google-client-id` | `UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_ID` |
| `unbbayes-google-client-secret` | `UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_SECRET` |
| `unbbayes-github-client-id` | `UNBBAYES_WEB_AUTH_GITHUB_CLIENT_ID` |
| `unbbayes-github-client-secret` | `UNBBAYES_WEB_AUTH_GITHUB_CLIENT_SECRET` |

Each app has these two addresses to come back to. They must match exactly:

| | Production | Preview |
|---|---|---|
| Google | `https://web.unbbayes.org/auth/callback/google` | `https://signin---unbbayes-web-ydsettmimq-uk.a.run.app/auth/callback/google` |
| GitHub | `https://web.unbbayes.org/auth/callback/github` | `https://signin---unbbayes-web-ydsettmimq-uk.a.run.app/auth/callback/github` |

**Try it, on a preview.** The tag is always `signin`, because the addresses above name it:

```bash
PROJECT=unbbayes PREVIEW=signin LIVE_DATABASE=1 deploy/cloudrun/deploy.sh
```

- **It is never promoted.** It sends whoever signs in back to its own address, so the script refuses `PROMOTE=signin`.
- **On the live database, an account made there is a real one.** So the script refuses until the live service runs Web 1.2.0 or
  later: an older one doesn't know private networks (#2968), and anyone with the id could open them there.
- **On another database** it can run earlier, and needs no `LIVE_DATABASE=1`: add
  `DATABASE_URL='jdbc:postgresql://HOST/DATABASE?sslmode=require' DATABASE_USER=USER`. The server uses the same password secret,
  `unbbayes-db-password`, so that database must accept the same password.

**Turn it on for everybody.** Like any other preview, with four more settings. Sign-in goes on for visitors with the promotion,
**and so does the REST API,** `/api/v1`, for scripts with an API token:

```bash
PROJECT=unbbayes PREVIEW=v120 SIGN_IN=on GRACE_END=2027-04-01T12:00:00Z PRIVACY_NOTICE=/privacy ACCOUNT_PURGE=delete LIVE_DATABASE=1 deploy/cloudrun/deploy.sh
PROJECT=unbbayes PROMOTE=v120 deploy/cloudrun/deploy.sh
```

`GRACE_END` is when networks from before accounts stop opening by their link, 90 days after sign-in goes on. Give
noon in UTC: with midnight, the editor names the day before to people in the Americas. The script refuses
a date less than 90 or more than 100 days away; a date that people were told before may stay until it has come. `PROMOTE` checks the 90 days again (#3859): if the preview is too old by then,
make it again with a new date. While sign-in is on, no later release changes the date. `SIGN_IN=on` also sets `UNBBAYES_WEB_ALLOW_DELETE=with-sign-in` and one instance. Later
previews keep sign-in, and the API with it, as it is on the live service, so they need none of the four. #1353 lists what must be true before this.

`PRIVACY_NOTICE=/privacy` is the privacy notice in the program (#3830). Without a notice the site would set cookies and have no cookie bar, so the script asks for it.
With `PREVIEW=signin` it is optional: give it to see the bar there. With any other preview it works before sign-in goes on, so that `https://web.unbbayes.org/privacy` opens
already then; Google asks for that link.

- **The words** are in `web/server/src/main/resources/privacy/`: `en.html`, `pt.html`, and the day from which they apply in `notice.properties`. Whoever changes the words
  changes the day. Rommel approves both, in a pull request with `gate:rommel`.
- **While that day is empty, the words are a placeholder.** The page then answers 503, and a server with sign-in on doesn't start, so the deploy fails and visitors notice nothing.
- **The script reads the page** on the preview's own address, and again before the promotion. It stops if the page doesn't open or says nothing about privacy, because the web server
  answers any unknown address with its start page. So the start page's HTML must not say *privacy*, and the notice's text has to be readable without JavaScript.
- **A notice somewhere else** works too: give its whole `https` address, which the script reads before it builds anything.
- **The terms of use come with it** (#3863): `PRIVACY_NOTICE=/privacy` also turns on `/terms`, whose words are in `web/server/src/main/resources/terms/`. The same rules hold:
  an empty day is a placeholder, and the script reads the page for its title. Sign-in never goes on without the terms, so `SIGN_IN=on` takes no notice somewhere else.

`ACCOUNT_PURGE=delete` removes what is left of a deleted account, a random ID and times, 7 days after the account was deleted (#3824). The notice says so, and by default
the server keeps that record. So the script asks for it with `SIGN_IN=on`, and `PROMOTE` refuses sign-in without it. **Try it first on a copy of the database:**

1. Start the preview with `PREVIEW=signin DATABASE_URL=… DATABASE_USER=… ACCOUNT_PURGE=list`. On this preview a deleted account is due at once and not after 7 days.
2. Sign in there with a test account that has no networks, delete the account, and start the same preview again. A minute after a visit, its log says
   `1 deleted accounts would be removed`. An account that had networks comes later, once they are gone.
3. Start it once more with `ACCOUNT_PURGE=delete`. A minute after a visit, `SELECT count(*) FROM users WHERE deleted_at IS NOT NULL` in the Neon console, **on the copy,**
   counts one less. The script refuses all this on the live database.

## Homework

[Homework](../design/web-homework.md) is off until `UNBBAYES_WEB_HOMEWORK_ENABLED=true`, and needs sign-in. It isn't ready
to be turned on yet. Once it has been on and students have copies:

- **With trouble in homework, turn the switch off; don't go back.** The copies still open and are still kept with it off.
- **Never go back to a version from before homework** while copies exist. It can't open them, and it deletes a guest's
  copy that wasn't edited for `guest.kept-for` (7 days), as any network of a guest.
- **Don't shorten `unbbayes.web.auth.guest-cookie-lifetime`.** A guest's cookie has to outlive the copy. The server checks
  that only while homework is on ([how long it must last](web-limits.md)).

## Turning sign-in on: deleting comes with it

A release deploy keeps the running service's settings, so a service from before Web 1.2.0 still has
`UNBBAYES_WEB_ALLOW_DELETE=false`. With `SIGN_IN=on`, `deploy.sh` sets it to `with-sign-in` in the same deploy as
`UNBBAYES_WEB_AUTH_MODE=on` (#3434): a guest with 3 networks is told to delete one. Afterwards `/api/info` must say
`"deleteAllowed":true`. If sign-in is turned off again, deleting goes off by itself.

The REST API doesn't follow by itself: the server reads its own setting, `UNBBAYES_WEB_API_V1_ENABLED`. `deploy.sh` sets both together, and the
[rollback](#roll-back) to the earlier revision takes both back. Look with `curl -s -o /dev/null -w '%{http_code}\n' https://web.unbbayes.org/api/v1/actions`:
200 when it is on, 404 when it is off.

## Turning sign-in on: check the end date

`unbbayes.web.auth.legacy-grace-end` says when networks from before accounts stop opening by their link
([what happens then](web-limits.md#networks-made-before-accounts)). It is the one setting that can delete people's
networks: with a date more than 7 days in the past, for example a wrong year, the server marks every unclaimed one that
nobody edited or restored in the last 7 days as deleted, **one minute after it starts**. Opening or querying a network does
not count.

**Right after the start, read the server's line about it:**

```bash
gcloud run services logs read unbbayes-web --region us-east4 --project unbbayes --limit 500 | grep "from before accounts"
```

- **Right:** `Networks from before accounts open by their link until 2027-04-01T12:00:00Z`, with the date you meant, the
  year too.
- **Wrong:** `Networks from before accounts no longer open by their link`, or `with no end`, or another date. Correct
  `UNBBAYES_WEB_AUTH_LEGACY_GRACE_END` and deploy again at once.

**If networks were deleted,** the log also says `Deleted 12 networks from before accounts that nobody claimed`. They can be
brought back for 7 days (`unbbayes.web.delete.retention`), and are then removed for good:

1. **Correct the date first,** and check the line above. Otherwise the next clean-up may delete them again. The right date
   alone does not bring them back: they answer `410 deleted_network`.
2. **Find the clean-up's time.** In the database (on Neon, the SQL Editor), run:

    ```sql
    SELECT deleted_at::text, count(*) FROM network
    WHERE state = 'legacy' AND deleted_at IS NOT NULL
    GROUP BY deleted_at ORDER BY deleted_at;
    ```

    One clean-up gives all its networks the very same time, the time of its line in the log. It runs once an hour, so there
    may be more than one. Any other row is a network that its owner deleted: leave it.
    `::text` shows the time whole: an SQL editor may otherwise cut its last digits, and step 3 then changes 0 rows.

3. **Bring them back,** once for each clean-up, with its time copied from step 2:

    ```sql
    UPDATE network SET deleted_at = NULL, restored_at = now()
    WHERE state = 'legacy' AND deleted_at = '2026-12-24 06:30:17.001+00';
    ```

    The number of rows is the number in the log. The networks open by their link again at once, without a restart.

For a single network, `POST /api/networks/{id}/restore` with `unbbayes.web.admin-token` in `X-Owner-Token` does the same.

## Cost

- **Cloud Run:** a monthly free tier of requests, CPU and memory; at light traffic with scale to zero it stays
  inside it. It starts costing money with sustained traffic, open WebSockets for hours, or raising `minScale`
  above 0.
- **Neon free plan:** 0.5 GB of storage; the storage cap (`unbbayes.web.limits.storage-bytes`, 1 GiB by default) is
  larger than that, so `service.yaml` lowers it to 400 MB with `UNBBAYES_WEB_LIMITS_STORAGE_BYTES`. Beyond the plan,
  Neon stops accepting writes or asks you to upgrade.
- **Artifact Registry / Cloud Build:** small free allowances; delete old images now and then.

### What keeps the database awake

Neon counts the hours in which the database is awake, and lets it sleep after 5 minutes without a query. An open editor keeps the server running,
also in a background tab that nobody uses. From Web 1.2.0 it doesn't keep the database awake (#3875). These things wake it:

- **somebody uses the site:** opens a network, edits, signs in, or calls the API;
- **the clean-ups,** a minute after the server starts and then every hour, all together. While somebody has an editor open, that is about 5 minutes awake in
  each hour;
- **an editor that connects again:** Cloud Run ends each connection after 60 minutes, and the editor opens a new one at once.

The health checks of `service.yaml` don't ask the database. `/actuator/health` without `/liveness` or `/readiness` does, so don't let a monitor call it
every few minutes. A connection that nobody uses is closed after 2 minutes (`spring.datasource.hikari.*` in `application-postgres.properties`): don't
set a keep-alive or a minimum of idle connections, because both ask the database again and again.

**What people notice:** the first thing that needs the database after a sleep waits until it is awake again, and then works. In an open editor the
page shows the edit at once and the server stores it a moment later; nothing is lost.

Verify these numbers on Google's and Neon's pricing pages before relying on them: they change.

## After the first deploy

Measure the cold start (a request after 15 minutes idle) and check a network is still there after the service
scaled to zero. Write both in issue #1266.

## Sign-in on your own server

A server you run yourself has no sign-in until you turn it on. With it, everybody has networks of their own, guests have smaller limits, and
networks are shared by links made for that: [Guests and accounts](../user-guide/web-editor.md#guests-and-accounts) shows what people see. It needs PostgreSQL,
which `docker compose` starts for you, and at least one place to sign in with.

1. **Choose the server's address,** the one people type, with no path: `https://web.example.org`, or `http://localhost:8080` to try it
   on your own computer. Any other address must be `https`. For a trial on `localhost` use Chrome: Safari's engine doesn't keep the
   sign-in and guest cookies without `https`, so there nobody stays signed in and **New network** goes back to the start page.
2. **Register an app** with Google, with GitHub or with both. It is free, and each gives you a client ID and a client secret. Give it this address to come back to:

    | | Where | Address to come back to |
    |---|---|---|
    | GitHub | Settings, Developer settings, OAuth Apps | `<the server's address>/auth/callback/github` |
    | Google | Google Cloud console, OAuth client of the type *Web application* | `<the server's address>/auth/callback/google` |

3. **Give the server the settings.** With `docker compose`, write a file `compose.override.yaml` next to `compose.yaml`. This one is for GitHub:

    ```yaml
    services:
      server:
        environment:
          UNBBAYES_WEB_AUTH_MODE: "on"
          UNBBAYES_WEB_AUTH_BASE_URL: http://localhost:8080
          UNBBAYES_WEB_ALLOWED_ORIGINS: http://localhost:8080
          UNBBAYES_WEB_AUTH_GITHUB_CLIENT_ID: ${GITHUB_CLIENT_ID}
          UNBBAYES_WEB_AUTH_GITHUB_CLIENT_SECRET: ${GITHUB_CLIENT_SECRET}
    ```

    For Google the names are `UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_ID` and `UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_SECRET`. The quotes around `"on"` are needed.
4. **Keep the secret out of files that others see.** Set `GITHUB_CLIENT_ID` and `GITHUB_CLIENT_SECRET` in the environment of the shell that starts the server, or in a
   file `.env` in the same folder that only you can read. Never commit either. On a hosted server, use its secret store.
5. **Start it** with `docker compose up`. The top bar now has **Sign in**. If a setting is missing, the server doesn't start,
   and the last lines of its log say which one.

**Another provider,** such as your university's, works if it speaks OpenID Connect. Set `unbbayes.web.auth.oidc.uni.name`, `issuer-uri`, `client-id` and `client-secret`,
where `uni` is an id of your choice. As environment variables: `UNBBAYES_WEB_AUTH_OIDC_UNI_NAME`, `..._ISSUERURI`, `..._CLIENTID` and
`..._CLIENTSECRET`, with no underscore inside the last word. The address to come back to ends in the id: `/auth/callback/uni`.

**Before you turn it on for others:**

- **Networks that are there already** belong to nobody, and open by their link as before. Set `UNBBAYES_WEB_AUTH_LEGACY_GRACE_END` to when that ends, a date
  and time such as `2030-01-31T12:00:00Z`, and tell people that they can claim theirs until then. Those that nobody claimed are deleted 7 days after that date.
  So [check the year](#turning-sign-in-on-check-the-end-date): with a date more than 7 days in the past, the server deletes them one minute after it starts, except
  those edited or restored in the last 7 days.
- **Your privacy notice.** Set `UNBBAYES_WEB_AUTH_PRIVACY_NOTICE` to its whole address, and not to `/privacy`: that page names who runs web.unbbayes.org. The sign-in dialog and the account menu then link
  to it, and the site gets a footer and a bar about cookies. Without it their link opens the Privacy section of our user guide, which is about our public copy, not yours.
- **Your terms of use,** if you have any. Set `UNBBAYES_WEB_AUTH_TERMS_OF_USE` to their whole address, and not to `/terms`, which is for web.unbbayes.org only. The sign-in dialog
  then says that people accept them, and the footer and the Help menu link them. The footer needs the notice above.
- **Behind a proxy** that ends TLS, set `UNBBAYES_WEB_TRUST_PROXY=true`.
- **The limits** of guests and accounts are settings too: [Safety limits](web-limits.md#guests-and-accounts-with-sign-in-on).

To turn sign-in off again, set the mode to `off` and keep the same version. Private networks then open for nobody until it is on again.

## Operators of other public servers

The same setting applies to any server others can reach. A server running rc1 lists every network: tell its
operator to read the [security note](../project/security-web-network-list.md), upgrade and set
`UNBBAYES_WEB_LIST_NETWORKS=gallery`.

# Hosting the web version on Google Cloud Run and Neon

The web version runs as one container on **Google Cloud Run**, with its networks in a free
**Neon** PostgreSQL database. At light traffic this costs nothing. There is no sign-in yet, so
read [the safety limits](web-limits.md) first: they are what keeps a public server from being
filled up or overloaded. Nothing in this repository holds a password; the database password lives
in Google Secret Manager.

## What you need to do once (about 30 minutes)

1. **Neon.** Create an account at neon.tech, a project, and pick the region nearest to your Cloud
   Run region (the script's default region, `us-east4`, is next to AWS `us-east-1`). Copy the connection details: host,
   database, user and password. The JDBC URL is
   `jdbc:postgresql://HOST/DATABASE?sslmode=require` (Neon requires TLS).
2. **Google Cloud project.** Create a project and link a billing account. Then create a **budget alert
   of $1** (Billing → Budgets & alerts), so a surprise reaches you by email.
3. **Enable the services** (replace `PROJECT`):

    ```bash
    gcloud services enable run.googleapis.com artifactregistry.googleapis.com \
        secretmanager.googleapis.com cloudbuild.googleapis.com --project PROJECT
    gcloud artifacts repositories create unbbayes --repository-format=docker \
        --location=us-east4 --project PROJECT
    ```

4. **Store the database password** in Secret Manager. Type it at the prompt so it never enters your
   shell history or a file:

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

## Deploy

From the repository root:

```bash
PROJECT=PROJECT DATABASE_URL='jdbc:postgresql://HOST/DATABASE?sslmode=require' \
DATABASE_USER=USER deploy/cloudrun/deploy.sh
```

The script builds the image with Cloud Build (`web/Dockerfile`), applies
`deploy/cloudrun/service.yaml` and prints the URL. Then check it:

```bash
SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh https://YOUR-URL
```

It checks `/actuator/health`, imports Asia and compares a posterior with the desktop's number. The
start page is at the same URL.

## How it is configured

| Setting | Value | Why |
|---|---|---|
| `--max-instances` (`maxScale`) | 1 | one server, so two instances never edit the same network apart |
| `minScale` | 0 | scales to zero when idle, which keeps it in the free tier; the first visit after a pause takes a few seconds |
| request timeout | 3600 s | WebSockets last up to 60 minutes; the editor reconnects |
| memory / CPU | 1 GiB / 1 | the compile-cost cap (`compile-cells`) is sized for this |
| session affinity | on | a returning client reaches the same instance |
| `UNBBAYES_WEB_ALLOW_REMOTE` | `true` | the server refuses to listen beyond this computer otherwise (#1263) |
| `UNBBAYES_WEB_TRUST_PROXY` | `true` | the per-client limits use `X-Forwarded-For` from Cloud Run's proxy |
| `UNBBAYES_WEB_ALLOW_DELETE` | `false` | with no sign-in, anyone could delete every network; the start page hides Delete (#1261) |
| `PORT` | set by Cloud Run | the server listens on it (default 8080) |
| probes | `/actuator/health/readiness`, `/liveness` | startup and liveness checks |

Flyway creates the tables on the first start. Networks live in Neon, so they survive scale-to-zero.

## Cost

- **Cloud Run:** a monthly free tier of requests, CPU and memory; at light traffic with scale to zero it
  stays inside it. It starts costing money with sustained traffic, open WebSockets for hours, or
  raising `minScale` above 0.
- **Neon free plan:** 0.5 GB of storage; the storage cap (`unbbayes.web.limits.storage-bytes`,
  1 GiB by default) is larger than that, so `service.yaml` lowers it to 400 MB with
  `UNBBAYES_WEB_LIMITS_STORAGE_BYTES`. Beyond the plan, Neon stops
  accepting writes or asks you to upgrade.
- **Artifact Registry / Cloud Build:** small free allowances; delete old images now and then.

Verify these numbers on Google's and Neon's pricing pages before relying on them: they change.

## After the first deploy

Measure the cold start (a request after 15 minutes idle) and check a network is still there after the
service scaled to zero. Write both in issue #1266.

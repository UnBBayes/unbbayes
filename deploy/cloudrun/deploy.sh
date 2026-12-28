#!/usr/bin/env bash
# Deploys the web version to Google Cloud Run (#1266). Run it from the repository root after the
# one-time setup in docs/developer/web-hosting.md. Nothing secret is read or printed here: the
# database password is in Secret Manager as "unbbayes-db-password".
#
# The modes (#1874, #2247), in the order a release uses them. HEAD must be a published release's web-v* tag in all of
# them but GATE_DROP; needs gcloud and the gh CLI, signed in.
#
#   Build: builds the tag's image and deploys nothing. GATE and PREVIEW use that image, and build it if it is missing:
#     PROJECT=unbbayes BUILD=1 deploy/cloudrun/deploy.sh
#
#   Gate copy: starts the image as a service of its own, unbbayes-web-gate, with an empty database that lives and dies
#   with it (service-gate.yaml), for the release gate's flows that create networks. It knows nothing of the live
#   database, and refuses to run when it is given its address. Drop it when the gate has run:
#     PROJECT=unbbayes GATE=1 deploy/cloudrun/deploy.sh
#     PROJECT=unbbayes GATE_DROP=1 deploy/cloudrun/deploy.sh
#
#   Preview, no traffic: deploys the tag's image as a new revision with 0% traffic under a
#   Cloud Run tag, so the web release gate runs on the deployed candidate before anyone sees it. The new
#   revision copies the live service's settings (database included), so no database values are needed:
#     PROJECT=unbbayes PREVIEW=v110 deploy/cloudrun/deploy.sh
#
#   Promote: sends 100% of traffic to that tag once the gate has passed and the go is given (at least an
#   hour after the preview, PLAYBOOK §5). Prints the rollback line:
#     PROJECT=unbbayes PROMOTE=v110 deploy/cloudrun/deploy.sh
#
#   Direct (the first deploy, or a change to service.yaml): builds the image and replaces the whole service
#   from service.yaml, which moves 100% of traffic at once:
#     PROJECT=my-project DATABASE_URL='jdbc:postgresql://HOST/neondb?sslmode=require' \
#     DATABASE_USER=neondb_owner deploy/cloudrun/deploy.sh
#
# Sign-in (#3557). The four values of the Google and GitHub apps are in Secret Manager; this script only names them:
#   Try it: a preview with sign-in on, always under the tag "signin", which PROMOTE refuses. It uses the live database, or
#   another one when DATABASE_URL and DATABASE_USER are given:
#     PROJECT=unbbayes PREVIEW=signin deploy/cloudrun/deploy.sh
#   Turn it on: a preview like any other, whose promotion turns sign-in on for everybody. GRACE_END is when networks from
#   before accounts stop opening by their link. PRIVACY_NOTICE=/privacy is the notice in the program (#3830); without
#   it the site would set cookies and have no cookie bar. Later previews keep sign-in as it is on the live service:
#     PROJECT=unbbayes PREVIEW=v120 SIGN_IN=on GRACE_END=2027-04-01T12:00:00Z PRIVACY_NOTICE=/privacy \
#       ACCOUNT_PURGE=delete deploy/cloudrun/deploy.sh
#   PRIVACY_NOTICE alone works with any PREVIEW: to see the bar on the "signin" one, or to show /privacy before sign-in goes on.
#   It can also be the whole https address of a notice somewhere else.
#   ACCOUNT_PURGE=delete removes what is left of a deleted account after 7 days, as the notice promises (#3824). Try it first on
#   the "signin" preview with another database, with "list", which only counts, and then "delete". There it takes accounts at
#   once instead of after 7 days, so that there is something to see.
#
# Two switches:
#   LIVE_DATABASE=1  lets a new version start on the live database, which its migrations change at once, before any traffic
#                    (#3303). Only with Rommel's go that names this change; docs/developer/web-hosting.md has the conditions.
#   DRY_RUN=1        prints every gcloud command and runs none. It needs no login, and its output can be pasted anywhere: values
#                    it would have to look up are shown as <...>.
set -euo pipefail
: "${PROJECT:?Google Cloud project id}"
PREVIEW="${PREVIEW:-}"
PROMOTE="${PROMOTE:-}"
BUILD="${BUILD:-}"
GATE="${GATE:-}"
GATE_DROP="${GATE_DROP:-}"
SIGN_IN="${SIGN_IN:-}"
GRACE_END="${GRACE_END:-}"
PRIVACY_NOTICE="${PRIVACY_NOTICE:-}"
ACCOUNT_PURGE="${ACCOUNT_PURGE:-}"
LIVE_DATABASE="${LIVE_DATABASE:-}"
DRY_RUN="${DRY_RUN:-}"
# The tag of the preview that tries sign-in. The callback addresses at Google and GitHub name it, so it never changes.
SIGN_IN_TAG=signin
# The server's own page with the privacy notice (#3830), as the server's setting names it (AuthProperties.OWN_NOTICE).
OWN_NOTICE=/privacy
# Its terms of use (#3863, AuthProperties.OWN_TERMS). They come with its own notice: both are the public copy's.
OWN_TERMS=/terms
modes=0
for mode in "$PREVIEW" "$PROMOTE" "$BUILD" "$GATE" "$GATE_DROP"; do
  [ -z "$mode" ] || modes=$((modes + 1))
done
if [ "$modes" -gt 1 ]; then
  echo "refusing: set one of BUILD, GATE, GATE_DROP, PREVIEW and PROMOTE, not several." >&2
  exit 1
fi
for mode in "$BUILD" "$GATE" "$GATE_DROP"; do
  if [ -n "$mode" ] && [ "$mode" != 1 ]; then
    echo "refusing: BUILD, GATE and GATE_DROP take the value 1, not \"$mode\"." >&2
    exit 1
  fi
done
for switch in "$LIVE_DATABASE" "$DRY_RUN"; do
  if [ -n "$switch" ] && [ "$switch" != 1 ]; then
    echo "refusing: LIVE_DATABASE and DRY_RUN take the value 1, not \"$switch\"." >&2
    exit 1
  fi
done
if [ "$PROMOTE" = "$SIGN_IN_TAG" ]; then
  echo "refusing: the preview \"$SIGN_IN_TAG\" is for trying sign-in and never gets the traffic. It sends whoever signs in back to its" >&2
  echo "own address, not to the public one. To turn sign-in on, make a preview with SIGN_IN=on and promote that." >&2
  exit 1
fi
if [ -n "$SIGN_IN$GRACE_END" ]; then
  if [ "$SIGN_IN" != on ] || [ -z "$PREVIEW" ] || [ "$PREVIEW" = "$SIGN_IN_TAG" ]; then
    echo "refusing: SIGN_IN=on and GRACE_END go together, with a PREVIEW other than \"$SIGN_IN_TAG\"." >&2
    exit 1
  fi
  if ! [[ "$GRACE_END" =~ ^20[0-9][0-9]-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])T([01][0-9]|2[0-3]):[0-5][0-9]:[0-5][0-9]Z$ ]]; then
    echo "refusing: SIGN_IN=on needs GRACE_END, a time such as 2027-04-01T12:00:00Z, not \"$GRACE_END\"." >&2
    exit 1
  fi
  if [ -z "$PRIVACY_NOTICE" ]; then
    echo "refusing: SIGN_IN=on needs PRIVACY_NOTICE, the address of the published privacy notice. Without it there is no cookie bar." >&2
    exit 1
  fi
  if [ "$PRIVACY_NOTICE" != "$OWN_NOTICE" ]; then
    echo "refusing: SIGN_IN=on needs PRIVACY_NOTICE=$OWN_NOTICE, which also brings the terms of use, $OWN_TERMS. A notice somewhere else brings none." >&2
    exit 1
  fi
  if [ "$ACCOUNT_PURGE" != delete ]; then
    echo "refusing: SIGN_IN=on needs ACCOUNT_PURGE=delete. The privacy notice says that the empty record of a deleted account is removed, and by default the server keeps it." >&2
    exit 1
  fi
fi
if [ -n "$ACCOUNT_PURGE" ]; then
  if [ -z "$PREVIEW" ] || ! [[ "$ACCOUNT_PURGE" =~ ^(list|delete)$ ]]; then
    echo "refusing: ACCOUNT_PURGE is \"list\" or \"delete\" and goes with a PREVIEW, not \"$ACCOUNT_PURGE\"." >&2
    exit 1
  fi
  if [ -z "$SIGN_IN" ] && { [ "$PREVIEW" != "$SIGN_IN_TAG" ] || [ -z "${DATABASE_URL:-}" ]; }; then
    echo "refusing: ACCOUNT_PURGE goes with SIGN_IN=on, or with PREVIEW=$SIGN_IN_TAG on another database. Later previews keep it." >&2
    exit 1
  fi
fi
if [ -n "$PRIVACY_NOTICE" ]; then
  if [ -z "$PREVIEW" ] || { [ "$PRIVACY_NOTICE" != "$OWN_NOTICE" ] && ! [[ "$PRIVACY_NOTICE" =~ ^https://[^[:space:]\|]+$ ]]; }; then
    echo "refusing: PRIVACY_NOTICE is $OWN_NOTICE or a whole https address, and goes with a PREVIEW, not \"$PRIVACY_NOTICE\"." >&2
    exit 1
  fi
fi
if [ -n "$GATE" ] && [ -n "${DATABASE_URL:-}${DATABASE_USER:-}" ]; then
  echo "refusing: the gate copy has a database of its own. Unset DATABASE_URL and DATABASE_USER." >&2
  exit 1
fi
for name in "$PREVIEW" "$PROMOTE"; do
  # A Cloud Run tag becomes part of a host name: lower-case letters, digits and dashes, starting with a letter.
  if [ -n "$name" ] && ! [[ "$name" =~ ^[a-z][a-z0-9-]{0,45}$ ]]; then
    echo "refusing: \"$name\" is not a valid Cloud Run tag (lower-case letters, digits, dashes; starts with a letter)." >&2
    exit 1
  fi
done
if [ "$modes" -eq 0 ]; then
  : "${DATABASE_URL:?JDBC URL of the Neon database (with ?sslmode=require)}"
  : "${DATABASE_USER:?database user}"
fi
if [ -n "$PREVIEW" ] && [ -n "${DATABASE_URL:-}${DATABASE_USER:-}" ]; then
  if [ "$PREVIEW" != "$SIGN_IN_TAG" ]; then
    echo "refusing: a preview that can be promoted uses the live database. Unset DATABASE_URL and DATABASE_USER." >&2
    exit 1
  fi
  : "${DATABASE_URL:?JDBC URL of the other database, together with DATABASE_USER}"
  : "${DATABASE_USER:?user of the other database, together with DATABASE_URL}"
fi
# An address copied from Neon may hold the password, which would then stand in the service's settings for all to read.
case "${DATABASE_URL:-}" in
  '') ;;
  *@* | *[Pp][Aa][Ss][Ss][Ww][Oo][Rr][Dd]=*)
    echo "refusing: DATABASE_URL holds a user or a password. Give jdbc:postgresql://HOST/DATABASE?sslmode=require." >&2
    exit 1 ;;
  jdbc:postgresql://*) ;;
  *)
    echo "refusing: DATABASE_URL must start with jdbc:postgresql://" >&2
    exit 1 ;;
esac
# us-east4 (Virginia) sits next to Neon's AWS us-east-1, so each query stays in the region
REGION="${REGION:-us-east4}"
REPO="${REPO:-unbbayes}"
SERVICE=unbbayes-web
# The gate copy's name and account are fixed, so that GATE_DROP can never delete the live service.
GATE_SERVICE=unbbayes-web-gate
GATE_ACCOUNT="$GATE_SERVICE@$PROJECT.iam.gserviceaccount.com"
# The public origin; a preview adds its own tag URL to the WebSocket's allowed origins (#1866, #1874).
HOSTED_ORIGIN="${HOSTED_ORIGIN:-https://web.unbbayes.org}"
# Each sign-in setting with the secret it comes from. Always these names, never a value.
SIGN_IN_SECRETS="UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_ID=unbbayes-google-client-id
UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_SECRET=unbbayes-google-client-secret
UNBBAYES_WEB_AUTH_GITHUB_CLIENT_ID=unbbayes-github-client-id
UNBBAYES_WEB_AUTH_GITHUB_CLIENT_SECRET=unbbayes-github-client-secret"

exec 3>&1 # where a dry run prints, also from inside $(...)
if [ -n "$DRY_RUN" ]; then
  echo "dry run: these commands are printed, not run"
  # the database's address is not for pasting
  [ -z "${DATABASE_URL:-}" ] || { DATABASE_URL="<DATABASE_URL>"; DATABASE_USER="<DATABASE_USER>"; }
fi

# Prints a command so that it can be read, and pasted into a shell.
show() {
  local line="" word
  for word in "$@"; do
    case "$word" in
      '' | *[!A-Za-z0-9_./:=,@-]*) word="'$word'" ;;
    esac
    line="$line $word"
  done
  echo " $line" >&3
}

# Runs gcloud. Every call of this script goes through here or through ask, so that a dry run misses none.
cloud() {
  if [ -n "$DRY_RUN" ]; then show gcloud "$@"; else gcloud "$@"; fi
}

# ask <what a dry run answers> <gcloud arguments...>: a question whose answer the script needs.
ask() {
  local pretend="$1"
  shift
  if [ -n "$DRY_RUN" ]; then
    show gcloud "$@"
    echo "$pretend"
  else
    gcloud "$@"
  fi
}

# Stops the script; a dry run says so and goes on, to show the rest. For what can only be right on the day.
refuse_today() {
  if [ -n "$DRY_RUN" ]; then echo "  (would stop here now: $1)"; return; fi
  echo "refusing: $1" >&2
  exit 1
}

# Dropping deploys nothing, so it works from any checkout.
if [ -n "$GATE_DROP" ]; then
  cloud run services delete "$GATE_SERVICE" --project "$PROJECT" --region "$REGION" --quiet
  [ -n "$DRY_RUN" ] || echo "dropped $GATE_SERVICE and its database"
  exit 0
fi

# A forgotten gate copy costs little, since it scales to zero, but it is a public server nobody looks after.
warn_gate_copy() {
  if cloud run services describe "$GATE_SERVICE" --project "$PROJECT" --region "$REGION" --format 'value(metadata.name)' 2>/dev/null \
      | grep -q .; then
    echo "WARNING: the gate copy $GATE_SERVICE still exists. Drop it: PROJECT=$PROJECT GATE_DROP=1 deploy/cloudrun/deploy.sh" >&2
  fi
}

# Only releases are deployed (Rommel's rule): HEAD must be exactly a web-v* tag whose GitHub release is
# published (not a draft). There is no override.
RELEASE_TAG="$(git describe --tags --exact-match HEAD 2>/dev/null || true)"
case "$RELEASE_TAG" in
  web-v*) ;;
  *) refuse_today "HEAD is not a web-v* release tag. Check out the release's tag (git checkout web-v1.0.0)." ;;
esac
# This checkout's service.yaml is for the server from Web 1.2.0 on (#3592).
if [[ "$RELEASE_TAG" =~ ^web-v([0-9]+)\.([0-9]+)\. ]] && [ $((10#${BASH_REMATCH[1]} * 1000 + 10#${BASH_REMATCH[2]})) -lt 1002 ]; then
  refuse_today "$RELEASE_TAG is older than Web 1.2.0, and the limits in this service.yaml are only for 1.2.0 and later (#3592)."
fi
if [ -z "$DRY_RUN" ]; then
  draft="$(gh release view "$RELEASE_TAG" --json isDraft -q .isDraft 2>/dev/null || echo missing)"
  if [ "$draft" != "false" ]; then
    echo "refusing: $RELEASE_TAG has no published GitHub release (state: $draft). Publish it first." >&2
    exit 1
  fi
fi

# --- What the live service is like now ---

# Reads the service: its address, and one line "percent|tag|revision|address" for each part of the traffic.
# (gcloud's value() can't take one entry out of a list: filter(...).url is a syntax error. Hence --flatten.)
read_service() {
  service_url="$(ask "https://<service host>" run services describe "$SERVICE" --project "$PROJECT" --region "$REGION" \
    --format 'value(status.url)')"
  traffic="$(ask "100||<live revision>|
|${PROMOTE:-tag}|<revision of the tag>|https://${PROMOTE:-tag}---<service host>" \
    run services describe "$SERVICE" --project "$PROJECT" --region "$REGION" --flatten 'status.traffic[]' \
    --format 'value[separator="|"](status.traffic.percent,status.traffic.tag,status.traffic.revisionName,status.traffic.url)')"
  live_revision="$(awk -F'|' '$1 == 100 { print $3; exit }' <<< "$traffic")"
}

# The plain settings of a revision, one NAME=value a line. A setting from a secret has no value here.
settings_of() {
  ask "SPRING_DATASOURCE_URL=<the live database>
SPRING_DATASOURCE_USERNAME=<its user>
UNBBAYES_WEB_ALLOWED_ORIGINS=$HOSTED_ORIGIN
UNBBAYES_WEB_ALLOW_DELETE=<as on the live service>" \
    run revisions describe "$1" --project "$PROJECT" --region "$REGION" --flatten 'spec.containers[].env[]' \
    --format 'value[separator="="](spec.containers.env.name,spec.containers.env.value)'
}

# setting <settings> <NAME>: its value, empty when it isn't set.
setting() {
  sed -n "s/^$2=//p" <<< "$1" | head -1
}

# signs_in <settings>: true when sign-in is on in them. The server takes any case.
signs_in() {
  [ "$(setting "$1" UNBBAYES_WEB_AUTH_MODE | tr -d ' ' | tr '[:upper:]' '[:lower:]')" = on ]
}

# A database's server and name. Only the first part of the host counts, without -pooler: at Neon it names the server, whatever
# follows it. Two servers that share it look like one, which errs on the safe side.
database_of() {
  local address="${1#jdbc:postgresql://}" server
  address="${address%%\?*}"
  server="${address%%[.:/]*}"
  tr '[:upper:]' '[:lower:]' <<< "${server%-pooler}/${address#*/}"
}

# info <address> <field>: a field of a server's /api/info; empty when it doesn't answer.
info() {
  if [ -n "$DRY_RUN" ]; then show curl "$1/api/info"; return; fi
  { curl -fsS --max-time 90 "$1/api/info" || true; } | sed -n "s/.*\"$2\":\"\([^\"]*\)\".*/\1/p"
}

# read_page <address> <name> <pattern>: stops unless the page opens and its text, not only its address, has the pattern. An
# answer of 200 is not enough: the web server gives its start page for any address it doesn't know. While a page of the
# program is a placeholder, it answers 503.
read_page() {
  local page
  if [ -n "$DRY_RUN" ]; then show curl "$1"; return; fi
  page="$(curl -fsSL --max-time 90 "$1")" || {
    echo "refusing: the $2 at $1 doesn't open. Publish it first." >&2
    exit 1
  }
  if ! grep -qiE "$3" <<< "${page//"$1"/}"; then
    echo "refusing: the page at $1 isn't the $2: its text doesn't have the words. Publish it first." >&2
    exit 1
  fi
}
read_notice() { read_page "$1" "privacy notice" 'privac[yi]'; } # "privacy" and "privacidade"
read_terms() { read_page "$1" "page with the terms of use" 'terms of use|termos de uso'; }

# Says which database a new version is about to start on, and asks for the switch when it is the live one.
check_database() {
  if [ "$1" = other ]; then
    echo "database: the one in DATABASE_URL, not the live one"
    return
  fi
  echo "database: THE LIVE ONE, which revision $live_revision uses. New migrations change it as soon as this version starts, before any traffic."
  if [ -z "$LIVE_DATABASE" ]; then
    refuse_today "LIVE_DATABASE=1 is missing. Set it only when #3303's conditions are met: the published version was tested on the new schema, Rommel made a restore point, and Rommel's go names the change to the live database."
  fi
}

# A server from before Web 1.2.0 doesn't know private networks (#2968): anyone with the id could open and edit there what
# an account makes, on the same database. So the live one must know them before any account exists.
check_live_keeps_networks_private() {
  local version
  version="$(info "$service_url" version)"
  if [ -n "$DRY_RUN" ]; then echo "  (stops here if that server is older than Web 1.2.0)"; return; fi
  if ! [[ "$version" =~ ^([0-9]+)\.([0-9]+)\. ]] || [ $((10#${BASH_REMATCH[1]} * 1000 + 10#${BASH_REMATCH[2]})) -lt 1002 ]; then
    echo "refusing: the live service runs version \"${version:-unknown}\". Before Web 1.2.0 a server doesn't know private networks (#2968)," >&2
    echo "so anyone with the id could open there what somebody with an account makes. Promote Web 1.2.0 with sign-in off first." >&2
    exit 1
  fi
}

# Every sign-in secret must have a version that can be used. This asks for its state, never for its value.
check_secrets() {
  local name missing=""
  for name in $(sed 's/.*=//' <<< "$SIGN_IN_SECRETS"); do
    if [ "$(ask ENABLED secrets versions describe latest --secret "$name" --project "$PROJECT" --format 'value(state)' | tr '[:lower:]' '[:upper:]')" != ENABLED ]; then
      missing="$missing $name"
    fi
  done
  if [ -n "$missing" ]; then
    echo "refusing: Secret Manager has no usable value for:$missing. Rommel stores them (docs/developer/web-hosting.md, \"Sign-in\")." >&2
    exit 1
  fi
}

# The number of days from 0000-03-01 to a date, YYYY-MM-DD, the same on macOS and Linux.
day_number() {
  local y=$((10#${1:0:4})) m=$((10#${1:5:2})) d=$((10#${1:8:2}))
  if [ "$m" -le 2 ]; then y=$((y - 1)); m=$((m + 12)); fi
  echo $((365 * y + y / 4 - y / 100 + y / 400 + (153 * (m - 3) + 2) / 5 + d - 1))
}
days_until() { echo $(($(day_number "$1") - $(day_number "$(date -u +%Y-%m-%d)"))); }

if [ -n "$PROMOTE" ]; then
  read_service
  row="$(awk -F'|' -v tag="$PROMOTE" '$2 == tag { print $3 "|" $4; exit }' <<< "$traffic")"
  url="${row#*|}"
  if [ -z "$row" ]; then
    echo "refusing: the service has no tag \"$PROMOTE\". Deploy it first with PREVIEW=$PROMOTE." >&2
    exit 1
  fi
  # What the tag serves must be this release (#1874), on the live database, and sign people in at the public address.
  promoted="$(settings_of "${row%%|*}")"
  if [ -z "$DRY_RUN" ]; then
    if signs_in "$promoted" && [ "$(setting "$promoted" UNBBAYES_WEB_AUTH_BASE_URL)" != "$HOSTED_ORIGIN" ]; then
      echo "refusing: tag \"$PROMOTE\" sends whoever signs in to another address than $HOSTED_ORIGIN." >&2
      exit 1
    fi
    if [ -n "$live_revision" ]; then
      live="$(settings_of "$live_revision")"
      if [ "$(database_of "$(setting "$promoted" SPRING_DATASOURCE_URL)")" != "$(database_of "$(setting "$live" SPRING_DATASOURCE_URL)")" ]; then
        echo "refusing: tag \"$PROMOTE\" doesn't use the live database." >&2
        exit 1
      fi
      # Two previews of one release may differ: made before and after sign-in went on, or with two end dates.
      if signs_in "$live" && ! signs_in "$promoted"; then
        echo "refusing: sign-in is on for everybody, and tag \"$PROMOTE\" would turn it off. Make the preview again: it then keeps sign-in." >&2
        exit 1
      fi
      if signs_in "$live" && [ "$(setting "$promoted" UNBBAYES_WEB_AUTH_LEGACY_GRACE_END)" != "$(setting "$live" UNBBAYES_WEB_AUTH_LEGACY_GRACE_END)" ]; then
        echo "refusing: tag \"$PROMOTE\" would change the date that people were told for networks from before accounts. Make the preview again." >&2
        exit 1
      fi
      # Sign-in goes on now, perhaps days after the preview was made (#3859). As there, a date from an earlier time with sign-in
      # on stays, but not once it has come.
      if signs_in "$promoted" && ! signs_in "$live"; then
        end="$(setting "$promoted" UNBBAYES_WEB_AUTH_LEGACY_GRACE_END)"
        if [ -z "$end" ]; then
          echo "refusing: tag \"$PROMOTE\" has sign-in on and no GRACE_END. Make the preview again, with SIGN_IN=on and GRACE_END." >&2
          exit 1
        fi
        days="$(days_until "$end")"
        if [ "$days" -lt 1 ] || { [ "$days" -lt 90 ] && [ "$end" != "$(setting "$live" UNBBAYES_WEB_AUTH_LEGACY_GRACE_END)" ]; }; then
          echo "refusing: GRACE_END $end of tag \"$PROMOTE\" is $days days from now, and people get at least 90. Make the preview again, with a new GRACE_END." >&2
          exit 1
        fi
      fi
    fi
    if signs_in "$promoted" && [ -z "$(setting "$promoted" UNBBAYES_WEB_AUTH_PRIVACY_NOTICE)" ]; then
      echo "refusing: tag \"$PROMOTE\" has sign-in on and no privacy notice, so no cookie bar. Make the preview again, with PRIVACY_NOTICE." >&2
      exit 1
    fi
    if signs_in "$promoted" && [ -z "$(setting "$promoted" UNBBAYES_WEB_AUTH_TERMS_OF_USE)" ]; then
      echo "refusing: tag \"$PROMOTE\" has sign-in on and no terms of use. Make the preview again, with PRIVACY_NOTICE=$OWN_NOTICE." >&2
      exit 1
    fi
    if signs_in "$promoted" && [ "$(setting "$promoted" UNBBAYES_WEB_ACCOUNT_PURGE)" != delete ]; then
      echo "refusing: tag \"$PROMOTE\" has sign-in on and would keep a record of deleted accounts, against the privacy notice. Make the preview again, with ACCOUNT_PURGE=delete." >&2
      exit 1
    fi
    # The second lock (#3696). A server that isn't told has v1 on, so only a plain "false" counts as off.
    if ! signs_in "$promoted" && [ "$(setting "$promoted" UNBBAYES_WEB_API_V1_ENABLED)" != false ]; then
      echo "refusing: tag \"$PROMOTE\" has REST v1 on and sign-in off, so anyone could use the API without an account. Make the preview again." >&2
      exit 1
    fi
  fi
  if [ "$(setting "${promoted:-}" UNBBAYES_WEB_AUTH_PRIVACY_NOTICE)" = "$OWN_NOTICE" ]; then
    if [ "$(setting "$promoted" UNBBAYES_WEB_AUTH_TERMS_OF_USE)" != "$OWN_TERMS" ]; then
      echo "refusing: tag \"$PROMOTE\" has the program's own privacy notice and not its terms of use. Make the preview again, with PRIVACY_NOTICE=$OWN_NOTICE." >&2
      exit 1
    fi
    read_notice "$url$OWN_NOTICE"
    read_terms "$url$OWN_TERMS"
  fi
  commit="$(info "$url" commit)"
  head="$(git rev-parse HEAD)"
  if [ -z "$DRY_RUN" ] && { [ "${#commit}" -lt 7 ] || [ "${head#"$commit"}" = "$head" ]; }; then
    echo "refusing: tag \"$PROMOTE\" serves commit \"${commit:-unknown}\", but $RELEASE_TAG is ${head:0:9}. Check out the release that the preview runs." >&2
    exit 1
  fi
  echo "promoting tag $PROMOTE ($url) to 100% of traffic; previous revision: ${live_revision:-unknown}"
  cloud run services update-traffic "$SERVICE" --project "$PROJECT" --region "$REGION" --to-tags "$PROMOTE=100"
  [ -n "$DRY_RUN" ] || echo "promoted. Check: SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh $HOSTED_ORIGIN"
  # The whole earlier revision, with its own settings: an older image may not start with the newer ones (#3447).
  echo "rollback: gcloud run services update-traffic $SERVICE --project $PROJECT --region $REGION --to-revisions ${live_revision:-<previous-revision>}=100"
  # The promoted revision still lists the preview's tag URL among its allowed WebSocket origins. That URL
  # serves this same revision, so allowing it opens nothing new; the next preview leaves it out.
  warn_gate_copy
  exit 0
fi

# gcloud builds submit uploads the working tree, so a modified or untracked file would be built into an
# image labelled as the release: the checkout must be clean.
if [ -n "$(git status --porcelain --untracked-files=normal)" ]; then
  [ -n "$DRY_RUN" ] || git status --short >&2
  refuse_today "the working tree is not clean (modified or untracked files). Use a fresh checkout of $RELEASE_TAG."
fi
echo "deploying release $RELEASE_TAG ($(git rev-parse --short HEAD)) to project $PROJECT${PREVIEW:+ as a no-traffic preview, tag $PREVIEW}${GATE:+ as the gate copy $GATE_SERVICE}${BUILD:+: only the image}"
# Always the commit, never a TAG from the environment: an image that exists under this name is used without a build.
TAG="$(git rev-parse --short HEAD)"
IMAGE="$REGION-docker.pkg.dev/$PROJECT/$REPO/unbbayes-web:$TAG"

# --- A preview's settings, decided before anything is built ---
#
# Cloud Run starts a new revision from the settings of the LATEST one, which may be a preview nobody promoted: after
# PREVIEW=signin, sign-in would be on in the next release. So everything a preview may change is written out each time, as it
# is on the revision that has the traffic.
updates="" # NAME=value|NAME=value
removes="" # NAME,NAME
set_to() { updates="$updates${updates:+|}$1=$2"; }
as_live() { # keeps the live revision's value of each setting, or its absence
  local name
  for name in "$@"; do
    if grep -q "^$name=" <<< "$live"; then set_to "$name" "$(setting "$live" "$name")"; else removes="$removes${removes:+,}$name"; fi
  done
}
# The privacy notice's address (#1353): the one given, once a notice opens there; otherwise the live revision's, or its absence.
privacy_notice() {
  if [ -z "$PRIVACY_NOTICE" ]; then as_live UNBBAYES_WEB_AUTH_PRIVACY_NOTICE UNBBAYES_WEB_AUTH_TERMS_OF_USE; return; fi
  # the program's own page opens only once the preview runs, so it is read then
  if [ "$PRIVACY_NOTICE" != "$OWN_NOTICE" ]; then read_notice "$PRIVACY_NOTICE"; fi
  set_to UNBBAYES_WEB_AUTH_PRIVACY_NOTICE "$PRIVACY_NOTICE"
  if [ "$PRIVACY_NOTICE" = "$OWN_NOTICE" ]; then set_to UNBBAYES_WEB_AUTH_TERMS_OF_USE "$OWN_TERMS"; else as_live UNBBAYES_WEB_AUTH_TERMS_OF_USE; fi
}
# in_file <name>: a setting's value in service.yaml. Stops when it isn't there, so that a preview can't go without it.
in_file() {
  local value
  value="$(awk -v name="$1" '$1 == "-" && $2 == "name:" && $3 == name { getline; sub(/^ *value: */, ""); gsub(/"/, ""); print; exit }' \
    deploy/cloudrun/service.yaml)"
  if [ -z "$value" ]; then echo "refusing: service.yaml has no value for $1." >&2; return 1; fi
  echo "$value"
}
if [ -n "$PREVIEW" ]; then
  # How many people (#3592) and networks (#4056) fit belongs to the release, not to the revision that is live now: from
  # service.yaml each time.
  concurrency="$(awk '$1 == "containerConcurrency:" { print $2; exit }' deploy/cloudrun/service.yaml)"
  for name in JAVA_TOOL_OPTIONS UNBBAYES_WEB_LIMITS_CONNECTIONS_PER_CLIENT UNBBAYES_WEB_LIMITS_NETWORKS; do
    value="$(in_file "$name")"
    set_to "$name" "$value"
  done
  read_service
  if [ -z "$service_url" ] || [ -z "$live_revision" ]; then
    echo "refusing: no revision of $SERVICE has all of the traffic, so the preview has no settings to start from." >&2
    exit 1
  fi
  live="$(settings_of "$live_revision")"
  live_database="$(setting "$live" SPRING_DATASOURCE_URL)"
  if [ -z "$live_database" ]; then
    echo "refusing: could not read which database revision $live_revision uses." >&2
    exit 1
  fi
  preview_url="https://$PREVIEW---${service_url#https://}"
  signed_in=""
  if [ "$PREVIEW" = "$SIGN_IN_TAG" ]; then
    signed_in=1
    if [ -n "${DATABASE_URL:-}" ] && [ "$(database_of "$DATABASE_URL")" != "$(database_of "$live_database")" ]; then
      check_database other
      set_to SPRING_DATASOURCE_URL "$DATABASE_URL"
      set_to SPRING_DATASOURCE_USERNAME "$DATABASE_USER"
      # at once and not after 7 days, so that the clean-up a minute after the start finds the accounts just deleted
      set_to UNBBAYES_WEB_ACCOUNT_DELETE_RETENTION PT0S
    elif [ -n "$ACCOUNT_PURGE" ]; then
      echo "refusing: DATABASE_URL is the live database, where ACCOUNT_PURGE would take people's accounts at once. Give a copy." >&2
      exit 1
    else
      removes="$removes${removes:+,}UNBBAYES_WEB_ACCOUNT_DELETE_RETENTION"
      check_live_keeps_networks_private
      check_database live
      as_live SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME
    fi
    set_to UNBBAYES_WEB_ACCOUNT_PURGE "${ACCOUNT_PURGE:-off}"
    set_to UNBBAYES_WEB_AUTH_MODE on
    set_to UNBBAYES_WEB_AUTH_BASE_URL "$preview_url"
    set_to UNBBAYES_WEB_ALLOW_DELETE with-sign-in
    set_to UNBBAYES_WEB_ALLOWED_ORIGINS "$preview_url"
    # With an end date, this copy would delete old networks from the database a minute after it starts.
    removes="$removes${removes:+,}UNBBAYES_WEB_AUTH_LEGACY_GRACE_END"
  else
    if signs_in "$live"; then
      signed_in=1
      if [ -n "$SIGN_IN" ]; then
        echo "refusing: sign-in is on already, and a preview keeps it. Leave out SIGN_IN and GRACE_END." >&2
        exit 1
      fi
      as_live UNBBAYES_WEB_AUTH_LEGACY_GRACE_END
    elif [ -n "$SIGN_IN" ]; then
      signed_in=1
      check_live_keeps_networks_private
      # A wrong year deletes networks (docs/developer/web-hosting.md). People get 90 days; a few more, since the go comes later.
      # A date from an earlier time with sign-in on stays, since people were told that one, but not once it has come: the preview
      # itself would delete networks a minute after it starts.
      days="$(days_until "$GRACE_END")"
      if [ "$days" -lt 1 ]; then
        echo "refusing: GRACE_END $GRACE_END has come already, so old networks would be deleted at once. Give a new date." >&2
        exit 1
      fi
      if [ "$GRACE_END" != "$(setting "$live" UNBBAYES_WEB_AUTH_LEGACY_GRACE_END)" ] && { [ "$days" -lt 90 ] || [ "$days" -gt 100 ]; }; then
        echo "refusing: GRACE_END $GRACE_END is $days days from now. It must be 90 days after sign-in goes on (90 to 100 from today)." >&2
        exit 1
      fi
      set_to UNBBAYES_WEB_AUTH_LEGACY_GRACE_END "$GRACE_END"
    else
      as_live UNBBAYES_WEB_AUTH_MODE UNBBAYES_WEB_AUTH_BASE_URL UNBBAYES_WEB_AUTH_LEGACY_GRACE_END UNBBAYES_WEB_ALLOW_DELETE
    fi
    if [ -n "$signed_in" ]; then
      set_to UNBBAYES_WEB_AUTH_MODE on
      set_to UNBBAYES_WEB_AUTH_BASE_URL "$HOSTED_ORIGIN"
      # in the same deploy as sign-in (#3434): a guest with 3 networks is told to delete one
      set_to UNBBAYES_WEB_ALLOW_DELETE with-sign-in
    fi
    # never what an earlier "signin" preview had: a new revision starts from the latest one
    as_live UNBBAYES_WEB_ACCOUNT_DELETE_RETENTION
    if [ -n "$ACCOUNT_PURGE" ]; then set_to UNBBAYES_WEB_ACCOUNT_PURGE "$ACCOUNT_PURGE"; else as_live UNBBAYES_WEB_ACCOUNT_PURGE; fi
    check_database live
    as_live SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME
    # The WebSocket accepts only the listed origins, so the preview needs its own URL there or every editor session on it
    # gets 403 (#1866). The live ones stay (#1874), without an earlier preview's.
    origins="$(setting "$live" UNBBAYES_WEB_ALLOWED_ORIGINS | tr ',' '\n' | { grep -vF -- "---${service_url#https://}" || true; } | paste -sd, -)"
    set_to UNBBAYES_WEB_ALLOWED_ORIGINS "${origins:-$HOSTED_ORIGIN},$preview_url"
  fi
  privacy_notice
  # REST v1 goes with sign-in (#3696, docs/design/rest-v1.md §7): API tokens work only there, and without accounts anyone could use
  # it. Always written, never taken over from the live revision, because a server that isn't told has it on.
  set_to UNBBAYES_WEB_API_V1_ENABLED "$([ -n "$signed_in" ] && echo true || echo false)"
  if [ -n "$signed_in" ]; then
    check_secrets
    secrets=(--update-secrets "$(sed 's/$/:latest/' <<< "$SIGN_IN_SECRETS" | paste -sd, -)")
    echo "sign-in and REST v1: ON, at $(tr '|' '\n' <<< "$updates" | sed -n 's/^UNBBAYES_WEB_AUTH_BASE_URL=//p')"
  else
    secrets=(--remove-secrets "$(sed 's/=.*//' <<< "$SIGN_IN_SECRETS" | paste -sd, -)")
    echo "sign-in: off, as on the live service, and REST v1 with it"
  fi
elif [ "$modes" -eq 0 ]; then
  # Direct mode. The first deploy has no service yet; later it replaces every setting with service.yaml's.
  # Asked with a list, which answers "none" and "I can't tell" differently: the second stops here.
  live_revision=""
  existing="$(ask "$SERVICE" run services list --project "$PROJECT" --region "$REGION" --filter "metadata.name=$SERVICE" \
    --format 'value(metadata.name)')"
  if [ -n "$existing" ]; then
    read_service
    if [ -z "$live_revision" ]; then
      echo "refusing: no revision of $SERVICE has all of the traffic, so its database and sign-in can't be checked." >&2
      exit 1
    fi
    live="$(settings_of "$live_revision")"
    if signs_in "$live"; then
      echo "refusing: sign-in is on, and service.yaml would turn it off. Use PREVIEW and PROMOTE." >&2
      exit 1
    fi
    if [ -n "$DRY_RUN" ] || [ "$(database_of "$DATABASE_URL")" = "$(database_of "$(setting "$live" SPRING_DATASOURCE_URL)")" ]; then
      check_database live
    else
      check_database other
    fi
  else
    check_database other
  fi
fi

# The build config goes in a real file: gcloud refuses --tag together with --config, and a
# process-substitution path (<(...)) isn't reliably uploaded with the source.
# DOCKER_BUILDKIT=1: web/Dockerfile's build stage is `FROM --platform=$BUILDPLATFORM` (the multi-arch image,
# #2180). Only BuildKit sets $BUILDPLATFORM; the classic builder that gcr.io/cloud-builders/docker runs by
# default leaves it empty and fails at step 1 ("failed to parse platform"), as the web-v1.1.0 deploy did.
build_config="$(mktemp)"
rendered="$(mktemp)"
trap 'rm -f "$build_config" "$rendered"' EXIT
# COMMIT: the upload has no .git, so the commit /api/info shows (#1392) comes in as a build argument, as in
# web-release.yml; without it the image says "unknown".
printf 'steps:\n- name: gcr.io/cloud-builders/docker\n  env: ["DOCKER_BUILDKIT=1"]\n  args: [build, -f, web/Dockerfile, --build-arg, "COMMIT=%s", -t, "%s", .]\nimages: ["%s"]\n' \
  "$(git rev-parse --short HEAD)" "$IMAGE" "$IMAGE" > "$build_config"
# The image's tag is the commit, so one that is there already is this release's: the gate copy and the preview then run
# the very same image.
if [ -n "$GATE$PREVIEW" ] && [ "$(ask missing artifacts docker images describe "$IMAGE" --project "$PROJECT" --format 'value(name)' 2>/dev/null || echo missing)" != missing ]; then
  echo "using the image that is already built: $IMAGE"
else
  cloud builds submit --project "$PROJECT" --region "$REGION" --config "$build_config" .
fi
if [ -n "$BUILD" ]; then
  echo "built: $IMAGE"
  echo "then:  PROJECT=$PROJECT GATE=1 deploy/cloudrun/deploy.sh"
  exit 0
fi

if [ -n "$GATE" ]; then
  if ! cloud iam service-accounts describe "$GATE_ACCOUNT" --project "$PROJECT" >/dev/null 2>&1; then
    echo "refusing: no service account $GATE_ACCOUNT. Without it the copy would run as the live service's account, which" >&2
    echo "may read the live database's password. Create it once (docs/developer/web-hosting.md, \"The gate copy\")." >&2
    exit 1
  fi
  # Known before the service exists, so the server can start with its own address among the allowed origins (#1866).
  number="$(ask "<project number>" projects describe "$PROJECT" --format 'value(projectNumber)')"
  if [ -z "$DRY_RUN" ] && ! [[ "$number" =~ ^[0-9]+$ ]]; then
    echo "refusing: could not read the number of project $PROJECT, which is part of the copy's address." >&2
    exit 1
  fi
  gate_url="https://$GATE_SERVICE-$number.$REGION.run.app"
  # For this one database. A new start of the service is a new, empty database with a new password.
  password="$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')"
  IMAGE="$IMAGE" GATE_URL="$gate_url" GATE_ACCOUNT="$GATE_ACCOUNT" GATE_PASSWORD="$password" \
    envsubst '${IMAGE} ${GATE_URL} ${GATE_ACCOUNT} ${GATE_PASSWORD}' < deploy/cloudrun/service-gate.yaml > "$rendered"
  # Cloud Run checks the setup first and changes nothing: only it knows all of its rules (#4035).
  cloud run services replace "$rendered" --project "$PROJECT" --region "$REGION" --dry-run
  cloud run services replace "$rendered" --project "$PROJECT" --region "$REGION"
  cloud run services add-iam-policy-binding "$GATE_SERVICE" --project "$PROJECT" --region "$REGION" \
    --member=allUsers --role=roles/run.invoker >/dev/null
  echo "gate copy: $gate_url"
  echo "check:     SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh $gate_url"
  echo "It starts empty again after about 15 minutes without a visit: run the gate in one go."
  echo "DROP IT when the gate has run: PROJECT=$PROJECT GATE_DROP=1 deploy/cloudrun/deploy.sh"
  exit 0
fi

if [ -n "$PREVIEW" ]; then
  # "^|^" makes | the list separator, because a value holds a comma. One instance, sign-in or not: limits per owner and the
  # order of edits live in one server's memory (service.yaml).
  cloud run deploy "$SERVICE" --project "$PROJECT" --region "$REGION" --image "$IMAGE" \
    --no-traffic --tag "$PREVIEW" --max-instances 1 --concurrency "$concurrency" \
    --update-env-vars "^|^$updates" ${removes:+--remove-env-vars "$removes"} "${secrets[@]}"
  if [ "$(setting "$(tr '|' '\n' <<< "$updates")" UNBBAYES_WEB_AUTH_PRIVACY_NOTICE)" = "$OWN_NOTICE" ]; then
    (read_notice "$preview_url$OWN_NOTICE" && read_terms "$preview_url$OWN_TERMS") || {
      echo "The preview \"$PREVIEW\" is there already, with 0% traffic. Don't promote it: PROMOTE refuses it too." >&2
      exit 1
    }
  fi
  if [ -n "$DRY_RUN" ]; then exit 0; fi
  echo "preview deployed with 0% traffic: $preview_url"
  echo "deployed at: $(date -u +%Y-%m-%dT%H:%M:%SZ) (the go comes at least 60 minutes later, PLAYBOOK §5)"
  echo "check:       SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh $preview_url"
  if [ "$PREVIEW" = "$SIGN_IN_TAG" ]; then
    echo "then:        sign in there with Google and with GitHub. This preview is never promoted."
  else
    echo "then:        PROJECT=$PROJECT PROMOTE=$PREVIEW deploy/cloudrun/deploy.sh"
  fi
  warn_gate_copy
  exit 0
fi

IMAGE="$IMAGE" DATABASE_URL="$DATABASE_URL" DATABASE_USER="$DATABASE_USER" \
  envsubst '${IMAGE} ${DATABASE_URL} ${DATABASE_USER}' < deploy/cloudrun/service.yaml > "$rendered"
cloud run services replace "$rendered" --project "$PROJECT" --region "$REGION"
cloud run services add-iam-policy-binding "$SERVICE" --project "$PROJECT" --region "$REGION" \
  --member=allUsers --role=roles/run.invoker >/dev/null
url="$(ask "https://<service host>" run services describe "$SERVICE" --project "$PROJECT" --region "$REGION" --format 'value(status.url)')"
echo "deployed: $url"
echo "check:    SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh $url"

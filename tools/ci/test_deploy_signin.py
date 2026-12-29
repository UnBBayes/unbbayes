"""Tests for sign-in and the live database in deploy/cloudrun/deploy.sh (#3557, #1353, #3303, #1874).

The script runs in a throw-away git repository, as in test_deploy_cloudrun.py, against a small copy of Cloud Run: a
``gcloud`` that keeps the service's revisions in a file. As on the real one, a new revision starts from the settings of the
LATEST revision, not from those of the one that has the traffic, so a test sees what one preview leaves for the next.
Nothing here reaches Google Cloud, GitHub or the web, and no value of a secret exists here.
"""
import datetime
import json
import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CLOUDRUN = ROOT / "deploy" / "cloudrun"
HOST = "unbbayes-web-abc123-uk.a.run.app"
PUBLIC = "https://web.unbbayes.org"
NOTICE = "https://site.example/privacy/"
LIVE_DB = "jdbc:postgresql://ep-live-1.neon.example/unbbayes?sslmode=require"
OTHER_DB = "jdbc:postgresql://ep-branch-2.neon.example/unbbayes?sslmode=require"
SECRETS = {
    "UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_ID": "unbbayes-google-client-id",
    "UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_SECRET": "unbbayes-google-client-secret",
    "UNBBAYES_WEB_AUTH_GITHUB_CLIENT_ID": "unbbayes-github-client-id",
    "UNBBAYES_WEB_AUTH_GITHUB_CLIENT_SECRET": "unbbayes-github-client-secret",
}
DATABASE_SECRET = {"SPRING_DATASOURCE_PASSWORD": "unbbayes-db-password"}
# What every preview takes from service.yaml, whatever the live revision has (#3592).
LIMITS = {name: re.search(r'- name: %s\b.*\n +value: "?([^"\n]+)' % name, (CLOUDRUN / "service.yaml").read_text())[1]
          for name in ("JAVA_TOOL_OPTIONS", "UNBBAYES_WEB_LIMITS_CONNECTIONS_PER_CLIENT", "UNBBAYES_WEB_LIMITS_NETWORKS")}

# Cloud Run, as far as the script uses it. state.json: revisions (oldest first), live, tags, secrets and their states.
GCLOUD = r'''#!/usr/bin/env python3
import json, os, sys
args, path = sys.argv[1:], os.environ["STUB_STATE"]
with open(os.environ["STUB_LOG"], "a") as log:
    log.write(json.dumps(args) + "\n")
state = json.load(open(path))
def option(name, default=""):
    return args[args.index(name) + 1] if name in args else default
def pairs(text):
    sep = ","
    if text.startswith("^"):
        sep, text = text[1:].split("^", 1)
    return dict(p.split("=", 1) for p in text.split(sep) if p)
def fail(why):
    sys.exit("ERROR: " + why)
if ")." in option("--format"):
    fail("Transform function expected")
what = " ".join(args[:3])
if what == "run services describe":
    if args[3] != "unbbayes-web" or not state["revisions"]:
        fail("Cannot find service")
    if option("--format") == "value(status.url)":
        print("https://" + state["host"])
    elif option("--flatten") == "status.traffic[]":
        print("100||%s|" % state["live"])
        for tag, name in state["tags"].items():
            print("|%s|%s|https://%s---%s" % (tag, name, tag, state["host"]))
elif what == "run services list":
    if state.get("broken"):
        fail("no network")
    if state["revisions"]:
        print("unbbayes-web")
elif what == "run services replace":
    state["revisions"].append({"name": "r9", "env": {}, "secrets": {}, "max": "1"})
    state["live"] = "r9"
elif what == "run revisions describe":
    revision = [r for r in state["revisions"] if r["name"] == args[3]][0]
    for name, value in revision["env"].items():
        print("%s=%s" % (name, value))
    for name in revision["secrets"]:
        print(name + "=")
elif what == "secrets versions describe":
    if option("--secret") not in state["secrets"]:
        fail("NOT_FOUND")
    print(state["secrets"][option("--secret")])
elif what.startswith("run deploy "):
    new = json.loads(json.dumps(state["revisions"][-1]))  # the latest, whoever has the traffic
    new["name"] = "r%d" % (len(state["revisions"]) + 1)
    for name in option("--remove-env-vars").split(","):
        new["env"].pop(name, None)
    for name in option("--remove-secrets").split(","):
        new["secrets"].pop(name, None)
    new["env"].update(pairs(option("--update-env-vars")))
    new["secrets"].update(pairs(option("--update-secrets")))
    new["max"] = option("--max-instances", new["max"])
    state["revisions"].append(new)
    state["tags"][option("--tag")] = new["name"]
    if "--no-traffic" not in args:
        state["live"] = new["name"]
elif what == "run services update-traffic":
    state["live"] = state["tags"][option("--to-tags").split("=")[0]]
elif what.startswith("artifacts docker images"):
    print("image")
json.dump(state, open(path, "w"))
'''

# The web servers: each says the version and the commit the test gave it.
CURL = r'''#!/usr/bin/env python3
import json, os, sys
state = json.load(open(os.environ["STUB_STATE"]))
with open(os.environ["STUB_LOG"] + ".curl", "a") as log:
    log.write(sys.argv[-1] + "\n")
if sys.argv[-1].endswith("/terms"):
    page = state.get("terms", "<h1>Termos de uso</h1>")
    print(page.replace("ADDRESS", sys.argv[-1]))
    sys.exit(0 if page else 22)
if "/privacy" in sys.argv[-1]:
    page = state.get("notice", "<h1>Aviso de privacidade</h1>")
    print(page.replace("ADDRESS", sys.argv[-1]))
    sys.exit(0 if page else 22)
if not state["version"]:
    sys.exit(22)
print(json.dumps({"service": "unbbayes-web-server", "version": state["version"], "coreVersion": "4.53.0",
                  "commit": state["commit"]}, separators=(",", ":")))
'''


def in_days(days):
    """The time that many days from now, as GRACE_END takes it."""
    return (datetime.datetime.now(datetime.timezone.utc) + datetime.timedelta(days=days)).strftime("%Y-%m-%dT00:00:00Z")


class SignInDeployTest(unittest.TestCase):

    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.tmp)
        stubs = self.tmp / "bin"
        stubs.mkdir()
        for name, body in (("gcloud", GCLOUD), ("curl", CURL), ("gh", "#!/bin/sh\necho false\n"), ("envsubst", "#!/bin/sh\ncat\n")):
            (stubs / name).write_text(body)
            (stubs / name).chmod(0o755)
        self.repo = self.tmp / "repo"
        shutil.copytree(CLOUDRUN, self.repo / "deploy" / "cloudrun")
        for command in (["init", "-q"], ["add", "."], ["commit", "-qm", "x"], ["tag", "web-v9.9.9"]):
            subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@example.org"] + command, cwd=self.repo, check=True)
        self.commit = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=self.repo, capture_output=True, text=True,
                                     check=True).stdout.strip()
        self.log = self.tmp / "calls.log"
        self.log.touch()
        self.state_file = self.tmp / "state.json"
        self.live_env = {"SPRING_DATASOURCE_URL": LIVE_DB, "SPRING_DATASOURCE_USERNAME": "owner",
                         "UNBBAYES_WEB_ALLOWED_ORIGINS": PUBLIC, "UNBBAYES_WEB_ALLOW_DELETE": "false",
                         "UNBBAYES_WEB_API_V1_ENABLED": "false",
                         "UNBBAYES_WEB_EXPOSURE_ACK": ""}
        self.write({"host": HOST, "live": "r1", "tags": {}, "version": "1.2.0", "commit": self.commit,
                    "secrets": {name: "enabled" for name in SECRETS.values()},
                    # five instances, so that a test sees whether the script itself says one
                    "revisions": [{"name": "r1", "env": self.live_env, "secrets": dict(DATABASE_SECRET), "max": "5"}]})

    def write(self, state):
        self.state_file.write_text(json.dumps(state))

    def state(self, **changes):
        """What Cloud Run has now, after changing some of it."""
        state = json.loads(self.state_file.read_text())
        state.update(changes)
        self.write(state)
        return state

    def latest(self):
        return self.state()["revisions"][-1]

    def deploy(self, shell="bash", **env):
        """Runs the script; answers the result and the gcloud calls it made."""
        self.log.write_text("")
        full = {"PATH": "%s:%s" % (self.tmp / "bin", os.environ["PATH"]), "HOME": str(self.tmp), "PROJECT": "proj",
                "STUB_LOG": str(self.log), "STUB_STATE": str(self.state_file)}
        if env.get("SIGN_IN") == "on" and "PREVIEW" in env:
            full.update(PRIVACY_NOTICE="/privacy", ACCOUNT_PURGE="delete")  # what turning it on always needs; a test can give others
        full.update(env)
        result = subprocess.run([shell, "deploy/cloudrun/deploy.sh"], cwd=self.repo, env=full, capture_output=True, text=True)
        return result, [json.loads(line) for line in self.log.read_text().splitlines()]

    def works(self, **env):
        result, calls = self.deploy(**env)
        self.assertEqual(result.returncode, 0, result.stderr)
        return result, calls

    def refused(self, why, **env):
        """The script stops for this reason, having only looked: nothing built, deployed or moved."""
        before = self.state()
        result, calls = self.deploy(**env)
        self.assertEqual(result.returncode, 1, result.stdout)
        self.assertIn(why, result.stderr)
        for call in calls:
            self.assertTrue({"describe", "list"} & set(call), "only questions before a refusal")
        self.assertEqual(before, self.state())

    def turn_on(self):
        """Production with sign-in on, the way the script does it."""
        end = in_days(91)
        self.works(PREVIEW="v120", SIGN_IN="on", GRACE_END=end, LIVE_DATABASE="1")
        self.works(PROMOTE="v120")
        return end

    # --- The preview that tries sign-in ---

    def test_the_sign_in_preview_signs_in_at_its_own_address_with_references_only(self):
        result, calls = self.works(PREVIEW="signin", LIVE_DATABASE="1")
        new, own = self.latest(), "https://signin---" + HOST
        self.assertEqual({**DATABASE_SECRET, **{k: v + ":latest" for k, v in SECRETS.items()}}, new["secrets"])
        self.assertEqual("on", new["env"]["UNBBAYES_WEB_AUTH_MODE"])
        self.assertEqual(own, new["env"]["UNBBAYES_WEB_AUTH_BASE_URL"])
        self.assertEqual(own, new["env"]["UNBBAYES_WEB_ALLOWED_ORIGINS"])
        self.assertEqual("with-sign-in", new["env"]["UNBBAYES_WEB_ALLOW_DELETE"])
        self.assertEqual("1", new["max"])
        self.assertEqual("r1", self.state()["live"], "nobody is sent there")
        self.assertIn("never promoted", result.stdout)
        for call in calls:
            self.assertNotIn("access", call, "a secret's value is never read")

    def test_the_sign_in_preview_has_no_end_date_for_old_networks(self):
        self.turn_on()
        self.works(PREVIEW="signin", LIVE_DATABASE="1")
        self.assertNotIn("UNBBAYES_WEB_AUTH_LEGACY_GRACE_END", self.latest()["env"])

    def test_the_sign_in_preview_is_never_promoted(self):
        self.works(PREVIEW="signin", LIVE_DATABASE="1")
        self.refused("never gets the traffic", PROMOTE="signin")

    def test_a_missing_or_disabled_secret_stops_it_by_name(self):
        secrets = self.state()["secrets"]
        del secrets["unbbayes-github-client-secret"]
        secrets["unbbayes-google-client-id"] = "destroyed"
        self.state(secrets=secrets)
        for env in ({"PREVIEW": "signin"}, {"PREVIEW": "v120", "SIGN_IN": "on", "GRACE_END": in_days(91)}):
            self.refused("no usable value for: unbbayes-google-client-id unbbayes-github-client-secret.", LIVE_DATABASE="1", **env)

    def test_no_accounts_while_the_live_service_does_not_know_private_networks(self):
        for version in ("1.1.0", "1.1.9", "0.9.0", ""):
            self.state(version=version)
            self.refused("Promote Web 1.2.0 with sign-in off first", PREVIEW="signin", LIVE_DATABASE="1")
            self.refused("Promote Web 1.2.0 with sign-in off first", PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(91),
                         LIVE_DATABASE="1")
        for version in ("1.2.0-rc1", "1.10.0", "2.0.0"):
            self.state(version=version)
            self.works(PREVIEW="signin", LIVE_DATABASE="1")

    # --- What a preview leaves for the next deploy ---

    def test_the_next_release_has_nothing_of_the_sign_in_preview(self):
        before = self.latest()
        for database in ({"LIVE_DATABASE": "1"}, {"DATABASE_URL": OTHER_DB, "DATABASE_USER": "somebody"}):
            self.works(PREVIEW="signin", **database)
            result, _ = self.works(PREVIEW="v121", LIVE_DATABASE="1")
            new = self.latest()
            self.assertIn("sign-in: off", result.stdout)
            self.assertEqual({**before["env"], **LIMITS, "UNBBAYES_WEB_ALLOWED_ORIGINS": "%s,https://v121---%s" % (PUBLIC, HOST)}, new["env"])
            self.assertEqual(before["secrets"], new["secrets"])

    def test_the_next_release_keeps_sign_in_as_it_is_on_the_live_service(self):
        end = self.turn_on()
        live = self.latest()
        self.works(PREVIEW="signin", DATABASE_URL=OTHER_DB, DATABASE_USER="somebody")
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        new = self.latest()
        self.assertEqual({**live["env"], "UNBBAYES_WEB_ALLOWED_ORIGINS": "%s,https://v121---%s" % (PUBLIC, HOST)}, new["env"])
        self.assertEqual(end, new["env"]["UNBBAYES_WEB_AUTH_LEGACY_GRACE_END"])
        self.assertEqual(live["secrets"], new["secrets"])
        self.assertEqual("1", new["max"])

    def test_the_live_origins_stay_without_an_earlier_previews(self):
        state = self.state()
        state["revisions"][0]["env"]["UNBBAYES_WEB_ALLOWED_ORIGINS"] = "%s,https://v110---%s,https://other.example" % (PUBLIC, HOST)
        self.write(state)
        self.works(PREVIEW="v120", LIVE_DATABASE="1")
        self.assertEqual("%s,https://other.example,https://v120---%s" % (PUBLIC, HOST), self.latest()["env"]["UNBBAYES_WEB_ALLOWED_ORIGINS"])

    # --- Turning sign-in on ---

    def test_turning_it_on_sets_deleting_the_address_and_one_instance_in_one_deploy(self):
        end = in_days(91)
        _, calls = self.works(PREVIEW="v120", SIGN_IN="on", GRACE_END=end, LIVE_DATABASE="1")
        self.assertEqual(1, len([c for c in calls if c[:2] == ["run", "deploy"]]))
        new = self.latest()
        for name, value in {"MODE": "on", "BASE_URL": PUBLIC, "LEGACY_GRACE_END": end}.items():
            self.assertEqual(value, new["env"]["UNBBAYES_WEB_AUTH_" + name])
        self.assertEqual("with-sign-in", new["env"]["UNBBAYES_WEB_ALLOW_DELETE"])
        self.assertEqual("1", new["max"])
        self.assertEqual("r1", self.state()["live"], "on for everybody only with the promotion")

    def test_the_privacy_notice_is_set_in_the_deploy_that_turns_it_on(self):
        name = "UNBBAYES_WEB_AUTH_PRIVACY_NOTICE"
        on = {"PREVIEW": "v120", "SIGN_IN": "on", "GRACE_END": in_days(91), "LIVE_DATABASE": "1"}
        self.refused("needs PRIVACY_NOTICE", PRIVACY_NOTICE="", **on)
        self.refused("brings the terms of use", PRIVACY_NOTICE=NOTICE, **on)
        elsewhere = dict(PREVIEW="v120", LIVE_DATABASE="1", PRIVACY_NOTICE=NOTICE)
        for wrong in ("http://site.example/privacy/", "site.example/privacy/", "https://a|X=1", "https://a b"):
            self.refused("or a whole https address", **{**elsewhere, "PRIVACY_NOTICE": wrong})
        self.refused("goes with a PREVIEW", PRIVACY_NOTICE=NOTICE, PROMOTE="v120")
        self.state(notice="")
        self.refused("doesn't open. Publish it first", **elsewhere)
        # 200 with the start page, as the web server answers for any address it doesn't know
        for other in ("<title>UnBBayes</title>", '<title>UnBBayes</title><link rel="canonical" href="ADDRESS">'):
            self.state(notice=other)
            self.refused("isn't the privacy notice", **elsewhere)
        self.state(notice="<h1>PRIVACY notice</h1>")
        self.turn_on()
        self.assertEqual("/privacy", self.latest()["env"][name])
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.assertEqual("/privacy", self.latest()["env"][name], "the next release keeps it")
        moved = "https://site.example/new/privacy/"
        self.works(PREVIEW="v122", PRIVACY_NOTICE=moved, LIVE_DATABASE="1")
        self.assertEqual(moved, self.latest()["env"][name])
        self.assertEqual("/terms", self.latest()["env"]["UNBBAYES_WEB_AUTH_TERMS_OF_USE"], "and the terms stay")

    def test_the_notice_in_the_program_is_read_on_the_preview_itself(self):
        """/privacy (#3830) opens only once the preview runs; a placeholder answers 503 and is never promoted."""
        name, asked = "UNBBAYES_WEB_AUTH_PRIVACY_NOTICE", self.tmp / "calls.log.curl"
        on = dict(PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(91), LIVE_DATABASE="1", PRIVACY_NOTICE="/privacy")
        self.works(**on)
        self.assertEqual("/privacy", self.latest()["env"][name])
        self.assertIn("https://v120---%s/privacy\n" % HOST, asked.read_text())
        self.assertNotIn(PUBLIC + "/privacy", asked.read_text(), "the live version has no such page yet")
        self.works(PROMOTE="v120")
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.assertEqual("/privacy", self.latest()["env"][name], "the next release keeps it")
        for page, why in (("", "doesn't open"), ("<title>UnBBayes</title>", "isn't the privacy notice")):
            self.state(notice=page)
            self.refused(why, PROMOTE="v121")
            for more in ({"PRIVACY_NOTICE": "/privacy"}, {}):  # given again, or kept from the live revision
                result, _ = self.deploy(PREVIEW="v122", LIVE_DATABASE="1", **more)
                self.assertEqual(1, result.returncode, result.stdout)
                self.assertIn(why, result.stderr)
                self.assertIn("with 0% traffic. Don't promote it", result.stderr)
                self.assertNotIn("then:", result.stdout, "no command that promotes it")

    def test_the_terms_of_use_come_with_the_notice_in_the_program(self):
        """/terms (#3863): both pages are the public copy's, and neither goes live as a placeholder."""
        name, on = "UNBBAYES_WEB_AUTH_TERMS_OF_USE", dict(SIGN_IN="on", GRACE_END=in_days(91), LIVE_DATABASE="1")
        self.works(PREVIEW="other", PRIVACY_NOTICE=NOTICE, LIVE_DATABASE="1")
        self.assertNotIn(name, self.latest()["env"], "another notice brings no terms of ours")
        self.works(PREVIEW="v120", PRIVACY_NOTICE="/privacy", **on)
        self.assertEqual("/terms", self.latest()["env"][name])
        self.assertIn("https://v120---%s/terms\n" % HOST, (self.tmp / "calls.log.curl").read_text())
        for page in ("", "<title>UnBBayes</title>"):
            self.state(terms=page)
            self.refused("terms of use", PROMOTE="v120")
        self.state(terms="<h1>Terms of use</h1>")
        state = self.state()
        del state["revisions"][-1]["env"][name]
        self.write(state)
        self.refused("sign-in on and no terms of use", PROMOTE="v120")
        state["revisions"][-1]["env"][name] = "https://site.example/terms/"
        self.write(state)
        self.refused("not its terms of use", PROMOTE="v120")
        state["revisions"][-1]["env"][name] = "/terms"
        self.write(state)
        self.works(PROMOTE="v120")
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.assertEqual("/terms", self.latest()["env"][name], "the next release keeps them")

    def test_the_notice_in_the_program_works_before_sign_in_goes_on(self):
        self.works(PREVIEW="v120", PRIVACY_NOTICE="/privacy", LIVE_DATABASE="1")
        self.assertEqual("/privacy", self.latest()["env"]["UNBBAYES_WEB_AUTH_PRIVACY_NOTICE"])
        self.assertNotEqual("on", self.latest()["env"].get("UNBBAYES_WEB_AUTH_MODE"))

    def test_the_sign_in_preview_can_show_the_cookie_bar_and_leaves_no_notice_behind(self):
        name = "UNBBAYES_WEB_AUTH_PRIVACY_NOTICE"
        self.works(PREVIEW="signin", PRIVACY_NOTICE=NOTICE, LIVE_DATABASE="1")
        self.assertEqual(NOTICE, self.latest()["env"][name])
        self.works(PREVIEW="signin", LIVE_DATABASE="1")
        self.assertNotIn(name, self.latest()["env"])

    def test_sign_in_without_a_privacy_notice_is_not_promoted(self):
        self.works(PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(91), LIVE_DATABASE="1")
        state = self.state()
        del state["revisions"][-1]["env"]["UNBBAYES_WEB_AUTH_PRIVACY_NOTICE"]
        self.write(state)
        self.refused("no privacy notice", PROMOTE="v120")

    def test_deleted_accounts_are_removed_wherever_everybody_signs_in(self):
        """The notice says that the empty record goes after 7 days, and the server keeps it by default (#3824)."""
        purge, retention = "UNBBAYES_WEB_ACCOUNT_PURGE", "UNBBAYES_WEB_ACCOUNT_DELETE_RETENTION"
        on = dict(PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(91), LIVE_DATABASE="1")
        for wrong in ("", "list"):
            self.refused("needs ACCOUNT_PURGE=delete", ACCOUNT_PURGE=wrong, **on)
        # tried before, on another database: its zero days must not reach the live one
        self.works(PREVIEW="signin", ACCOUNT_PURGE="delete", DATABASE_URL=OTHER_DB, DATABASE_USER="owner")
        self.works(**on)
        self.assertEqual("delete", self.latest()["env"][purge])
        self.assertNotIn(retention, self.latest()["env"])
        state = self.state()
        for value in ("off", "list", None):
            state["revisions"][-1]["env"].pop(purge, None)
            state["revisions"][-1]["env"].update({} if value is None else {purge: value})
            self.write(state)
            self.refused("would keep a record of deleted accounts", PROMOTE="v120")
        state["revisions"][-1]["env"][purge] = "delete"
        self.write(state)
        self.works(PROMOTE="v120")
        self.refused("Later previews keep it", PREVIEW="v121", ACCOUNT_PURGE="delete", LIVE_DATABASE="1")
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.assertEqual("delete", self.latest()["env"][purge], "the next release keeps it")

    def test_the_purge_of_accounts_is_tried_on_another_database_only(self):
        purge, retention = "UNBBAYES_WEB_ACCOUNT_PURGE", "UNBBAYES_WEB_ACCOUNT_DELETE_RETENTION"
        other = dict(PREVIEW="signin", DATABASE_URL=OTHER_DB, DATABASE_USER="owner")
        for value in ("list", "delete"):
            self.works(ACCOUNT_PURGE=value, **other)
            self.assertEqual((value, "PT0S"), (self.latest()["env"][purge], self.latest()["env"][retention]))
            self.refused("on another database", PREVIEW="signin", ACCOUNT_PURGE=value, LIVE_DATABASE="1")
            self.refused("DATABASE_URL is the live database", PREVIEW="signin", ACCOUNT_PURGE=value, LIVE_DATABASE="1",
                         DATABASE_URL=LIVE_DB, DATABASE_USER="owner")
        self.refused('"list" or "delete"', ACCOUNT_PURGE="off", **other)
        self.refused('"list" or "delete"', ACCOUNT_PURGE="delete", PROMOTE="v120")
        self.works(PREVIEW="signin", LIVE_DATABASE="1")
        self.assertEqual("off", self.latest()["env"][purge], "on the live database the preview removes nobody")
        self.assertNotIn(retention, self.latest()["env"])

    def test_the_rest_api_goes_on_and_off_together_with_sign_in(self):
        """API tokens work only on /api/v1, and without accounts it must not be open to everybody (#3696)."""
        def v1():
            return self.latest()["env"]["UNBBAYES_WEB_API_V1_ENABLED"]
        self.works(PREVIEW="signin", LIVE_DATABASE="1")
        self.assertEqual("true", v1())
        self.works(PREVIEW="v119", LIVE_DATABASE="1")
        self.assertEqual("false", v1(), "sign-in is off for everybody still")
        self.turn_on()
        self.assertEqual("true", v1())
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.assertEqual("true", v1(), "the next release keeps both")

    def test_the_rest_api_is_never_taken_over_from_the_live_revision(self):
        for live in ("true", None):  # switched on by hand, or not set at all, which the server takes as on
            state = self.state()
            env = state["revisions"][0]["env"]
            env.pop("UNBBAYES_WEB_API_V1_ENABLED", None)
            if live:
                env["UNBBAYES_WEB_API_V1_ENABLED"] = live
            self.write(state)
            self.works(PREVIEW="v120", LIVE_DATABASE="1")
            self.assertEqual("false", self.latest()["env"]["UNBBAYES_WEB_API_V1_ENABLED"])

    def test_a_revision_with_the_rest_api_and_no_sign_in_is_not_promoted(self):
        self.works(PREVIEW="v120", LIVE_DATABASE="1")
        for value in ("true", "", None):
            state = self.state()
            env = state["revisions"][-1]["env"]
            env.pop("UNBBAYES_WEB_API_V1_ENABLED", None)
            if value is not None:
                env["UNBBAYES_WEB_API_V1_ENABLED"] = value
            self.write(state)
            self.refused("REST v1 on and sign-in off", PROMOTE="v120")

    def test_the_way_back_is_the_whole_earlier_revision(self):
        self.works(PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(91), LIVE_DATABASE="1")
        result, _ = self.works(PROMOTE="v120")
        self.assertEqual("r2", self.state()["live"])
        self.assertIn("rollback: gcloud run services update-traffic unbbayes-web --project proj --region us-east4 --to-revisions r1=100",
                      result.stdout)

    def test_the_end_date_is_90_days_away(self):
        for wrong in (in_days(89), in_days(101), in_days(456)):
            self.refused("It must be 90 days", PREVIEW="v120", SIGN_IN="on", GRACE_END=wrong, LIVE_DATABASE="1")
        self.refused("has come already", PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(-275), LIVE_DATABASE="1")
        for wrong in ("", "2027-13-01T00:00:00Z", "2027-04-01", "2027-04-01T00:00:00Z|X=1"):
            self.refused("needs GRACE_END", PREVIEW="v120", SIGN_IN="on", GRACE_END=wrong, LIVE_DATABASE="1")
        for right in (90, 100):
            self.works(PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(right), LIVE_DATABASE="1")

    def test_the_end_date_is_still_90_days_away_when_sign_in_goes_on(self):
        """The preview may be days old when it is promoted (#3859)."""
        name = "UNBBAYES_WEB_AUTH_LEGACY_GRACE_END"
        self.works(PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(92), LIVE_DATABASE="1")

        def ends(days, told=None):
            state = self.state()
            state["revisions"][-1]["env"][name] = "" if days is None else in_days(days)
            state["revisions"][0]["env"][name] = "" if told is None else in_days(told)
            self.write(state)

        ends(89)
        self.refused("89 days from now", PROMOTE="v120")
        self.assertEqual("r1", self.state()["live"])
        ends(None)
        self.refused("no GRACE_END", PROMOTE="v120")
        ends(0, told=0)
        self.refused("0 days from now", PROMOTE="v120")
        ends(40, told=40)  # from an earlier time with sign-in on: people were told this date
        self.works(PROMOTE="v120")
        state = self.state()
        state["live"] = "r1"
        self.write(state)
        ends(90)
        self.works(PROMOTE="v120")
        # a later release, while sign-in is on: the date stays, however near it is
        state = self.state()
        state["revisions"][-1]["env"][name] = in_days(3)
        self.write(state)
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.works(PROMOTE="v121")
        self.assertEqual(in_days(3), self.latest()["env"][name])

    def test_an_end_date_that_people_were_told_before_stays_valid(self):
        state = self.state()
        state["revisions"][0]["env"]["UNBBAYES_WEB_AUTH_LEGACY_GRACE_END"] = in_days(40)
        self.write(state)
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.assertEqual(in_days(40), self.latest()["env"]["UNBBAYES_WEB_AUTH_LEGACY_GRACE_END"], "kept while sign-in is off")
        self.works(PREVIEW="v122", SIGN_IN="on", GRACE_END=in_days(40), LIVE_DATABASE="1")

    def test_an_end_date_that_has_come_is_refused_even_if_people_were_told_it(self):
        for days in (0, -1, -30):
            state = self.state()
            state["revisions"][0]["env"]["UNBBAYES_WEB_AUTH_LEGACY_GRACE_END"] = in_days(days)
            self.write(state)
            self.refused("has come already", PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(days), LIVE_DATABASE="1")
        self.works(PREVIEW="v120", SIGN_IN="on", GRACE_END=in_days(91), LIVE_DATABASE="1")

    def test_the_days_are_counted_right(self):
        script = (CLOUDRUN / "deploy.sh").read_text()
        function = re.search(r"(?ms)^day_number\(\) \{.*?^\}", script)[0]
        days = [datetime.date(2026, 12, 24) + datetime.timedelta(days=n) for n in range(0, 1600, 7)]
        out = subprocess.run(["bash", "-c", function + '\nfor d in "$@"; do day_number "$d"; done', "x"] + [str(d) for d in days],
                             capture_output=True, text=True, check=True).stdout.split()
        self.assertEqual([(d - days[0]).days for d in days], [int(n) - int(out[0]) for n in out])

    def test_sign_in_switches_that_do_not_fit_are_refused(self):
        end = in_days(91)
        for env in ({"PREVIEW": "signin", "SIGN_IN": "on", "GRACE_END": end}, {"PROMOTE": "v120", "SIGN_IN": "on"},
                    {"GATE": "1", "SIGN_IN": "on"}, {"PREVIEW": "v120", "GRACE_END": end}, {"PREVIEW": "v120", "SIGN_IN": "off", "GRACE_END": end}):
            self.refused("SIGN_IN=on and GRACE_END go together", **env)
        self.turn_on()
        self.refused("sign-in is on already", PREVIEW="v121", SIGN_IN="on", GRACE_END=end, LIVE_DATABASE="1")

    # --- Promoting ---

    def test_only_the_release_that_is_checked_out_is_promoted(self):
        self.works(PREVIEW="v120", LIVE_DATABASE="1")
        for commit in ("unknown", "0123abcde", ""):
            self.state(commit=commit)
            self.refused("Check out the release that the preview runs", PROMOTE="v120")

    def test_a_revision_with_another_address_or_database_is_not_promoted_under_any_tag(self):
        self.works(PREVIEW="signin", LIVE_DATABASE="1")
        self.state(tags={"v120": "r2"})
        self.refused("sends whoever signs in to another address", PROMOTE="v120")
        state = self.state()
        state["revisions"][1]["env"].update({"UNBBAYES_WEB_AUTH_MODE": "off", "SPRING_DATASOURCE_URL": OTHER_DB})
        self.write(state)
        self.refused("doesn't use the live database", PROMOTE="v120")

    def test_a_preview_from_before_sign_in_went_on_does_not_turn_it_off(self):
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.turn_on()
        self.refused("would turn it off", PROMOTE="v121")
        self.works(PREVIEW="v121", LIVE_DATABASE="1")
        self.works(PROMOTE="v121")
        self.assertEqual("on", self.latest()["env"]["UNBBAYES_WEB_AUTH_MODE"])

    def test_a_second_preview_does_not_change_the_date_people_were_told(self):
        self.works(PREVIEW="v121", SIGN_IN="on", GRACE_END=in_days(95), LIVE_DATABASE="1")
        self.turn_on()
        self.refused("would change the date that people were told", PROMOTE="v121")

    # --- The database ---

    def test_nothing_starts_on_the_live_database_without_its_own_switch(self):
        same = LIVE_DB.replace("ep-live-1.", "EP-live-1-pooler.").replace("/unbbayes", ":5432/unbbayes")
        longer = LIVE_DB.replace("ep-live-1.", "ep-live-1.c-2.")
        for env in ({"PREVIEW": "signin", "DATABASE_URL": longer, "DATABASE_USER": "u"},
                    {"PREVIEW": "v120"}, {"PREVIEW": "signin"}, {"PREVIEW": "signin", "DATABASE_URL": same, "DATABASE_USER": "u"},
                    {"DATABASE_URL": same, "DATABASE_USER": "u"}):
            self.refused("Rommel made a restore point", **env)
            result, _ = self.deploy(**env)
            self.assertIn("database: THE LIVE ONE, which revision r1 uses", result.stdout)
        self.refused("take the value 1", PREVIEW="v120", LIVE_DATABASE="yes")

    def test_the_sign_in_preview_can_use_another_database(self):
        # then no account reaches the live one, whatever version runs there
        self.state(version="1.1.0")
        result, _ = self.works(PREVIEW="signin", DATABASE_URL=OTHER_DB, DATABASE_USER="somebody")
        self.assertIn("database: the one in DATABASE_URL, not the live one", result.stdout)
        self.assertEqual(OTHER_DB, self.latest()["env"]["SPRING_DATASOURCE_URL"])
        self.assertEqual("somebody", self.latest()["env"]["SPRING_DATASOURCE_USERNAME"])
        self.refused("uses the live database", PREVIEW="v120", DATABASE_URL=OTHER_DB, DATABASE_USER="u")
        self.assertEqual(1, self.deploy(PREVIEW="signin", DATABASE_URL=OTHER_DB)[0].returncode)

    def test_a_password_in_the_database_address_is_refused_and_not_repeated(self):
        for address in ("postgresql://u:pa55@h/db", "jdbc:postgresql://h/db?user=u&password=pa55"):
            self.refused("holds a user or a password", PREVIEW="signin", DATABASE_URL=address, DATABASE_USER="u")
            result, _ = self.deploy(PREVIEW="signin", DATABASE_URL=address, DATABASE_USER="u")
            self.assertNotIn("pa55", result.stdout + result.stderr)

    def test_replacing_the_service_does_not_turn_sign_in_off(self):
        self.turn_on()
        state = self.state()
        state["revisions"][-1]["env"]["UNBBAYES_WEB_AUTH_MODE"] = "ON"
        self.write(state)
        self.refused("service.yaml would turn it off", DATABASE_URL=LIVE_DB, DATABASE_USER="u", LIVE_DATABASE="1")

    def test_the_first_deploy_has_no_live_database(self):
        self.state(revisions=[])
        result, calls = self.works(DATABASE_URL=LIVE_DB, DATABASE_USER="u")
        self.assertIn(["run", "services", "replace"], [c[:3] for c in calls])
        self.assertIn("not the live one", result.stdout)

    def test_not_knowing_whether_there_is_a_service_is_not_having_none(self):
        self.state(broken=True)
        self.refused("no network", DATABASE_URL=LIVE_DB, DATABASE_USER="u")

    # --- The dry run ---

    def test_a_dry_run_runs_nothing_and_shows_no_address_of_a_database(self):
        modes = ({"PREVIEW": "signin"}, {"PREVIEW": "signin", "DATABASE_URL": OTHER_DB, "DATABASE_USER": "somebody"}, {"PREVIEW": "v120"},
                 {"PREVIEW": "v120", "SIGN_IN": "on", "GRACE_END": in_days(91)}, {"PROMOTE": "v120"}, {"BUILD": "1"}, {"GATE": "1"},
                 {"GATE_DROP": "1"}, {"DATABASE_URL": LIVE_DB, "DATABASE_USER": "somebody"})
        for env in modes:
            for live_database in ({}, {"LIVE_DATABASE": "1"}):
                result, calls = self.works(DRY_RUN="1", **env, **live_database)
                self.assertEqual([], calls, env)
                self.assertIn("  gcloud ", result.stdout)
                for hidden in ("neon.example", "somebody", HOST):
                    self.assertNotIn(hidden, result.stdout + result.stderr)

    def test_a_dry_run_prints_the_commands_that_the_real_run_makes(self):
        # apart from the values that it cannot know
        for env in ({"PREVIEW": "signin"}, {"PREVIEW": "v120", "SIGN_IN": "on", "GRACE_END": in_days(91)}, {"PREVIEW": "v121"}):
            dry, _ = self.works(DRY_RUN="1", LIVE_DATABASE="1", **env)
            printed = [line.split()[1:4] for line in dry.stdout.splitlines() if line.startswith("  gcloud ")]
            _, calls = self.works(LIVE_DATABASE="1", **env)
            made = [call[:3] for call in calls if "unbbayes-web-gate" not in call]
            self.assertEqual([c for c in made], [c for c in printed if c[:2] != ["builds", "submit"]], env)
            for secret in SECRETS.values():
                self.assertEqual(env["PREVIEW"] != "v121", secret in dry.stdout)

    def test_a_dry_run_works_from_any_checkout_and_says_what_would_stop_it(self):
        subprocess.run(["git", "tag", "-d", "web-v9.9.9"], cwd=self.repo, check=True, capture_output=True)
        (self.repo / "stray.txt").write_text("x")
        result, calls = self.works(DRY_RUN="1", PREVIEW="signin")
        self.assertEqual([], calls)
        for why in ("HEAD is not a web-v* release tag", "the working tree is not clean", "LIVE_DATABASE=1 is missing"):
            self.assertIn("would stop here now: " + why, result.stdout)


if __name__ == "__main__":
    unittest.main()

"""Tests for R1's never-seen networks (#2854). Run: (cd mcp/eval/r1 && python3 -m unittest -v test_never_seen)

No model is called. The tests that build networks need Java with the UnBBayes libraries (UNBBAYES_EVAL_CLASSPATH)
and skip without it.
"""
import copy
import itertools
import json
import os
import tempfile
import unittest

import never_seen as ns
import t4_conversations as t4
from test_t4_conversations import java_ready


def reply(name="incident", subject="Beehive losses"):
    """One of T4's own networks in the writer's form (written before the prompt, so it breaks some requirements)."""
    spec = t4.spec_from_tuples(name, t4.NETWORKS[name])
    sit = t4.SITUATIONS[name]
    (var, state), = sit["e0"].items()
    return {"subject": subject, "story": sit["story"], "noticed": {"variable": var, "state": state}, "nodes": spec["nodes"]}


def row(p, **given):
    return {"given": given, "p": p}


def good():
    """A made-up 12-variable reply that keeps every requirement."""
    nodes = []

    def add(name, states, parents=()):
        by = {n["name"]: n["states"] for n in nodes}
        rows = []
        for i, c in enumerate(itertools.product(*[by[p] for p in parents])):
            first = 0.15 + 0.6 * ((i * 5) % 7) / 7
            rest = [(1 - first) / (len(states) - 1)] * (len(states) - 1)
            rows.append({"given": dict(zip(parents, c)), "p": [first] + rest})
        nodes.append({"name": name, "description": "What %s says." % name, "states": list(states),
                      "parents": list(parents), "cpt": rows})
    yn, lmh = ("yes", "no"), ("low", "medium", "high")
    add("Queen", yn)
    add("Mites", lmh)
    add("Food", lmh)
    add("Brood", yn, ["Queen", "Mites"])
    add("Strength", lmh, ["Brood", "Food"])
    add("Noise", yn, ["Strength"])
    add("Flights", yn, ["Strength", "Food"])
    add("DeadBees", yn, ["Mites"])
    add("Honey", yn, ["Strength"])
    add("Smell", yn, ["Brood"])
    add("Robbing", yn, ["Strength"])
    add("Wax", yn, ["Robbing", "Food"])
    return {"subject": "Beehive losses", "story": "The keeper saw few bees flying today.",
            "noticed": {"variable": "Flights", "state": "no"}, "nodes": nodes}


def broken(change):
    obj = copy.deepcopy(good())
    change(obj)
    return ns.requirements(obj)


class Requirements(unittest.TestCase):

    def test_a_good_reply_keeps_them_all(self):
        self.assertEqual(ns.requirements(good()), [])

    def test_the_prompt_is_the_one_of_the_ruling(self):
        self.assertTrue(ns.prompt_text().startswith("Design one small Bayesian network"))

    def test_each_requirement_is_checked(self):
        def node(o, name):
            return next(n for n in o["nodes"] if n["name"] == name)
        cases = {
            "banned subject": lambda o: o.update(subject="Hospital triage"),
            "no subject": lambda o: o.pop("subject"),
            "no story": lambda o: o.update(story=" "),
            "the story has a number": lambda o: o.update(story="It lost 3 bees."),
            "not one or two sentences": lambda o: o.update(story="One. Two. Three."),
            "no list of nodes": lambda o: o.pop("nodes"),
            "CamelCase": lambda o: node(o, "Wax").update(name="wax_1"),
            "no one-line description": lambda o: node(o, "Wax").update(description=""),
            "no list of states": lambda o: node(o, "Wax").pop("states"),
            "11 variables": lambda o: o["nodes"].pop(),
            "the same name": lambda o: node(o, "Wax").update(name="Smell"),
            "has 4 states": lambda o: node(o, "Wax").update(states=["a", "b", "c", "d"]),
            "short lower-case": lambda o: node(o, "Wax").update(states=["Yes", "no"]),
            "names a state twice": lambda o: node(o, "Wax").update(states=["no", "no"]),
            "unknown parent": lambda o: node(o, "Wax").update(parents=["Robbing", "Rain"]),
            "names a parent twice": lambda o: node(o, "Wax").update(parents=["Food", "Food"]),
            "form a cycle": lambda o: node(o, "Queen").update(parents=["Wax"]),
            "variables without parents": lambda o: node(o, "Queen").update(parents=["Food"]),
            "1 of 2 rows": lambda o: node(o, "Smell")["cpt"].pop(),
            "two rows for the same": lambda o: node(o, "Smell")["cpt"].append(node(o, "Smell")["cpt"][0]),
            "outside 0.01 to 0.99": lambda o: node(o, "Queen")["cpt"][0].update(p=[1.0, 0.0]),
            "sums to 0.900": lambda o: node(o, "Queen")["cpt"][0].update(p=[0.5, 0.4]),
            "one number per state": lambda o: node(o, "Queen")["cpt"][0].update(p=[0.5, "0.5"]),
            "does not name the parents": lambda o: node(o, "Smell")["cpt"][0].update(given={}),
            "unknown parent state": lambda o: node(o, "Smell")["cpt"][0].update(given={"Brood": "maybe"}),
            "not in the network": lambda o: o.update(noticed={"variable": "Flights", "state": "few"}),
            "noticed variable has no parent": lambda o: o.update(noticed={"variable": "Queen", "state": "no"}),
        }
        for wanted, change in cases.items():
            with self.subTest(wanted):
                self.assertTrue(any(wanted in b for b in broken(change)), broken(change))

    def test_the_counts_over_the_whole_network(self):
        def lose_three_states(o):
            for n in o["nodes"]:
                if n["name"] == "Food":
                    n["states"] = ["low", "high"]
        self.assertTrue(any("2 variables with 3 states" in b for b in broken(lose_three_states)))

        def split(o):
            for n in o["nodes"]:
                if n["name"] == "DeadBees":
                    n["parents"], n["cpt"] = [], [row([0.5, 0.5])]
        self.assertTrue(any("connected" in b for b in broken(split)))

        def four_parents(o):
            o["nodes"][-1]["parents"] = ["Robbing", "Food", "Mites", "Queen"]
        self.assertTrue(any("4 parents" in b for b in broken(four_parents)))

    def test_a_row_sum_within_two_hundredths_is_allowed_and_rescaled(self):
        obj = good()
        obj["nodes"][0]["cpt"][0]["p"] = [0.5, 0.48]
        self.assertEqual(ns.requirements(obj), [])
        self.assertAlmostEqual(sum(ns.as_written("x", obj)["nodes"][0]["cpt"][0]["p"]), 1)

    def test_reading_the_reply(self):
        text = json.dumps(good())
        self.assertIsNotNone(ns.parse_reply(text)[0])
        self.assertIsNotNone(ns.parse_reply("```json\n%s\n```" % text)[0])
        self.assertEqual(ns.parse_reply(" ")[1], "an empty reply")
        for bad in ("", "Here it is: " + text, text[:-1], "[1]"):
            self.assertIsNone(ns.parse_reply(bad)[0], bad[:20])

    def test_banned_words_and_repeated_subjects(self):
        for s in ("Car repair", "Medical diagnosis", "Winery quality", "Student grades", "Online shop returns", "CarRepair", "student_grades"):
            self.assertIsNotNone(ns.banned_word(s), s)
        for s in ("Carpentry", "Bakery sourdough", "Export of tea", "Aquarium care"):
            self.assertIsNone(ns.banned_word(s), s)
        self.assertTrue(ns.subject_words("Aquarium troubleshooting") & ns.subject_words("Home aquariums"))
        self.assertTrue(ns.subject_words("OfficePrinter") & ns.subject_words("a printer that jams"))
        self.assertFalse(ns.subject_words("Diagnosing a home aquarium") & ns.subject_words("Diagnosing a home oven"))

    def test_the_harness_networks_miss_only_what_they_really_miss(self):
        self.assertEqual(ns.requirements(reply("incident")), ["1 variables with 3 states, not at least 3"])
        self.assertEqual(ns.requirements(reply("ads")), ["11 variables, not 12 to 14",
                                                         "0 variables with 3 states, not at least 3"])


class Numbers(unittest.TestCase):

    def test_unround_is_reproducible_and_small(self):
        spec = ns.as_written("x", good())
        a, b = ns.unround(spec, 7), ns.unround(spec, 7)
        self.assertEqual(a, b)
        self.assertNotEqual(a, ns.unround(spec, 8))
        for old, new in zip(spec["nodes"], a["nodes"]):
            for r, s in zip(old["cpt"], new["cpt"]):
                self.assertEqual(r["given"], s["given"])
                self.assertAlmostEqual(sum(s["p"]), 1, places=9)
                self.assertTrue(all(abs(p - round(p, 4)) < 1e-9 and 0 < p < 1 for p in s["p"]))
                self.assertLess(max(abs(p - q) for p, q in zip(r["p"], s["p"])), 0.25)


class Conversation(unittest.TestCase):

    def test_the_candidates_follow_the_rule(self):
        spec = ns.as_written("x", good())
        found = ns.candidate_situations(spec, {"variable": "Flights", "state": "no"}, "s", 1)
        above = {"Strength", "Food", "Brood", "Queen", "Mites"}
        states = {n["name"]: n["states"] for n in spec["nodes"]}
        self.assertEqual({s["T"][0] for s in found}, above)
        for s in found:
            self.assertEqual(s["T"][1], states[s["T"][0]][0])
            used = [s["T"][0], s["S1"][0], s["S2"][0], "Flights"]
            self.assertEqual(len(set(used)), 4)
            self.assertEqual((len(states[used[1]]), len(states[used[2]])), (2, 2))
        self.assertEqual(found, ns.candidate_situations(spec, {"variable": "Flights", "state": "no"}, "s", 1))

    def test_the_bounds_on_the_answers(self):
        q = [0.4, 0.5, 0.5, 0.3, 0.5, 0.5, 0.3, 0.5, 0.5, 0.5, 0.5, 0.4]
        self.assertTrue(ns.good_answers(q))
        self.assertFalse(ns.good_answers(q[:4] + [0.99] + q[5:]))
        self.assertFalse(ns.good_answers(q[:2] + [0.44] + q[3:]))
        self.assertFalse(ns.good_answers(q[:6] + [0.37] + q[7:]))


class CommittedRecord(unittest.TestCase):
    """The record of the real run, checked without Java."""

    def replies(self):
        for a in ns.record()["attempts"]:
            with open(ns.reply_path(a["seed"]), encoding="utf-8") as f:
                yield a, json.load(f)

    def test_every_reply_is_kept_from_seed_1_on_with_what_pins_it(self):
        rec = ns.record()
        self.assertEqual([a["seed"] for a in rec["attempts"]], list(range(1, len(rec["attempts"]) + 1)))
        self.assertEqual(len(os.listdir(ns.REPLIES)), len(rec["attempts"]))
        self.assertEqual([a["seed"] for a in rec["attempts"] if a["verdict"] == "accepted"],
                         [n["seed"] for n in rec["networks"]])
        self.assertEqual(tuple(n["name"] for n in rec["networks"]), ns.NAMES)
        for a, r in self.replies():
            self.assertEqual((r["seed"], r["model"], r["digest"], r["options"], r["prompt_sha256"]),
                             (a["seed"], ns.MODEL, ns.MODEL_DIGEST, ns.OPTIONS, ns.PROMPT_SHA256))
            self.assertTrue(r["ollama_version"] and r["date"])

    def test_the_used_networks_come_from_the_replies(self):
        rec = ns.record()
        for i, n in enumerate(rec["networks"]):
            with open(ns.reply_path(n["seed"]), encoding="utf-8") as f:
                obj = ns.parse_reply(json.load(f)["reply"])[0]
            self.assertEqual(ns.requirements(obj), [])
            written = ns.as_written(n["name"], obj)
            self.assertEqual(json.loads(json.dumps(ns.unround(written, ns.SEED + 10 * i)["nodes"])), n["nodes"])
            self.assertEqual(n["situation"]["story"], obj["story"].strip())
            self.assertEqual(n["situation"]["e0"], {obj["noticed"]["variable"]: obj["noticed"]["state"]})


@unittest.skipUnless(java_ready(), "needs Java and UNBBAYES_EVAL_CLASSPATH")
class WithUnBBayes(unittest.TestCase):

    def test_a_good_reply_is_accepted_with_a_conversation(self):
        with tempfile.TemporaryDirectory() as d:
            v = ns.judge(json.dumps(good()), "new_a", d)
            self.assertEqual(v["verdict"], "accepted", v["reasons"])
            n = v["network"]
            sit = {k: tuple(x) if isinstance(x, list) else x for k, x in n["situation"].items()}
            truth = t4.truths(os.path.join(d, "new_a.net"), t4.questions_for(sit))
            self.assertTrue(ns.good_answers(truth))
            self.assertLess(max(r["residual"] for r in t4.residuals(truth)), 1e-5)
            again = ns.judge(json.dumps(good()), "new_b", d, ["Bee hive losses"])
            self.assertEqual(again["verdict"], "rejected")

    def test_replies_are_taken_in_seed_order_and_all_are_recorded(self):
        other = good()
        other["subject"] = "Sourdough"
        texts = ["not json", json.dumps(good()), json.dumps(good()), json.dumps(other), "never asked for"]
        with tempfile.TemporaryDirectory() as d:
            replies = os.path.join(d, "replies")
            asked = []

            def next_reply(seed):
                asked.append(seed)
                return {"seed": seed, "date": "2026-12-24", "reply": texts[seed - 1]}
            made = ns.judge_all(d, replies, next_reply)
            self.assertEqual(asked, [1, 2, 3, 4])
            self.assertEqual([a["verdict"] for a in made["attempts"]], ["rejected", "accepted", "rejected", "accepted"])
            self.assertEqual([(n["name"], n["seed"]) for n in made["networks"]], [("new_a", 2), ("new_b", 4)])
            self.assertEqual(made, ns.judge_all(d, replies))  # verify reads the same verdicts back

    def test_judging_the_kept_replies_again_gives_the_record(self):
        with tempfile.TemporaryDirectory() as d:
            self.assertEqual(json.loads(json.dumps(ns.judge_all(d))), ns.record())


if __name__ == "__main__":
    unittest.main()

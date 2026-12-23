#!/usr/bin/env python3
"""R6 pilot: reference tables for the 30 items (reference author: a Claude Sonnet subagent, 2026-12-23).

Every table is computed here directly by a Python function written for its item. No script
is parsed. Run:  python3 -I reference_tables.py   (writes tables.json next to this file).

Canonical row order: parents in context order; within a parent, instances in entity order (for a
parent with two ordinary variables, the first variable varies slowest); within an instance, states
in declared order; the first instance of the first parent varies slowest (itertools.product order).
Only parent instances are enumerated; the child's own ordinary variables are bound to one entity.
"""
import itertools, json, os
from decimal import Decimal as D

HERE = os.path.dirname(os.path.abspath(__file__))
B = ["true", "false"]


def node(name, args, states):
    return {"name": name, "args": args, "states": states}


def T(child_states, mapping):
    """Distribution from a dict of state -> decimal string; states left out get 0. Must sum to 1."""
    out = {s: D("0") for s in child_states}
    for k, v in mapping.items():
        assert k in out, k
        out[k] = D(v) if not isinstance(v, D) else v
    assert sum(out.values()) == D("1"), (mapping, sum(out.values()))
    return out


def cnt(lst, v):
    return sum(1 for x in lst if x == v)


def anyv(lst, *vs):
    return any(x in vs for x in lst)


def allv(lst, *vs):
    return all(x in vs for x in lst)


def noisy(leak, strengths):
    """P(true) = 1 - (1-leak) * prod(1-p) over active causes (exact decimals)."""
    q = D("1") - D(leak)
    for s in strengths:
        q *= D("1") - D(s)
    return D("1") - q


ITEMS = []


def item(id, cat, child, parents, grounding):
    def deco(fn):
        ITEMS.append(dict(id=id, category=cat, child=child, parents=parents, grounding=grounding, fn=fn))
        return fn
    return deco


# ---------------------------------------------------------------- if-any / if-all with a default
C = node("SepsisRisk", [("p", "Patient")], ["Low", "Elevated", "High"])
@item("r6-01", "ifany_ifall", C, [node("LabAbnormal", [("t", "Test")], B)], {"Patient": 1, "Test": 3})
def f01(p, C=C):
    if anyv(p["LabAbnormal"], "true"):
        return T(C["states"], {"Low": "0.1", "Elevated": "0.3", "High": "0.6"})
    return T(C["states"], {"Low": "0.9", "Elevated": "0.08", "High": "0.02"})


C = node("OnTimeDelivery", [("o", "Order")], B)
@item("r6-02", "ifany_ifall", C, [node("CheckpointClear", [("c", "Checkpoint")], B)], {"Order": 1, "Checkpoint": 4})
def f02(p, C=C):
    if allv(p["CheckpointClear"], "true"):
        return T(B, {"true": "0.95", "false": "0.05"})
    return T(B, {"true": "0.35", "false": "0.65"})


C = node("BreachAlert", [("h", "Host")], ["None", "Suspicious", "Confirmed"])
@item("r6-03", "ifany_ifall", C, [node("MalwareFlag", [("h", "Host")], B), node("FailedLogin", [("u", "Account")], B)],
      {"Host": 1, "Account": 3})
def f03(p, C=C):
    if p["MalwareFlag"][0] == "true":
        return T(C["states"], {"Suspicious": "0.15", "Confirmed": "0.85"})
    if anyv(p["FailedLogin"], "true"):
        return T(C["states"], {"None": "0.5", "Suspicious": "0.45", "Confirmed": "0.05"})
    return T(C["states"], {"None": "0.97", "Suspicious": "0.03"})


C = node("AlgalBloom", [("l", "Lake")], B)
@item("r6-04", "ifany_ifall", C, [node("HighPhosphate", [("s", "Station")], B), node("WarmWater", [("l", "Lake")], B)],
      {"Lake": 1, "Station": 3})
def f04(p, C=C):
    allhp = allv(p["HighPhosphate"], "true")
    warm = p["WarmWater"][0] == "true"
    if allhp and warm:
        return T(B, {"true": "0.8", "false": "0.2"})
    if allhp:
        return T(B, {"true": "0.3", "false": "0.7"})
    return T(B, {"true": "0.05", "false": "0.95"})


C = node("FraudAlert", [("t", "Transaction")], ["Clear", "Review", "Block"])
@item("r6-05", "ifany_ifall", C, [node("VelocityBreach", [("w", "Window")], B), node("ForeignIP", [("t", "Transaction")], B),
                                  node("NewDevice", [("t", "Transaction")], B)], {"Transaction": 1, "Window": 2})
def f05(p, C=C):
    vb = p["VelocityBreach"]
    if allv(vb, "true"):
        return T(C["states"], {"Clear": "0.05", "Review": "0.25", "Block": "0.7"})
    if anyv(vb, "true") and p["ForeignIP"][0] == "true":
        return T(C["states"], {"Clear": "0.2", "Review": "0.5", "Block": "0.3"})
    if anyv(vb, "true"):
        return T(C["states"], {"Clear": "0.7", "Review": "0.3"})
    return T(C["states"], {"Clear": "0.95", "Review": "0.05"})


C = node("PumpFailure", [("u", "Unit")], B)
@item("r6-06", "ifany_ifall", C, [node("VibrationHigh", [("b", "Bearing")], B), node("TempHigh", [("b", "Bearing")], B)],
      {"Unit": 1, "Bearing": 3})
def f06(p, C=C):
    pairs = list(zip(p["VibrationHigh"], p["TempHigh"]))
    if any(v == "true" and t == "true" for v, t in pairs):
        return T(B, {"true": "0.7", "false": "0.3"})
    if any(v == "true" or t == "true" for v, t in pairs):
        return T(B, {"true": "0.2", "false": "0.8"})
    return T(B, {"true": "0.02", "false": "0.98"})


C = node("StudentStanding", [("s", "Student")], ["Poor", "Fair", "Good", "Excellent"])
@item("r6-07", "ifany_ifall", C, [node("ExamResult", [("e", "Exam")], ["Failed", "Passed"]),
                                  node("Attendance", [("s", "Student")], ["Low", "High"])], {"Student": 1, "Exam": 3})
def f07(p, C=C):
    ex = p["ExamResult"]
    att = p["Attendance"][0]
    if allv(ex, "Passed") and att == "High":
        return T(C["states"], {"Fair": "0.1", "Good": "0.4", "Excellent": "0.5"})
    if allv(ex, "Passed"):
        return T(C["states"], {"Poor": "0.1", "Fair": "0.4", "Good": "0.4", "Excellent": "0.1"})
    if allv(ex, "Failed"):
        return T(C["states"], {"Poor": "0.7", "Fair": "0.25", "Good": "0.05"})
    return T(C["states"], {"Poor": "0.2", "Fair": "0.4", "Good": "0.3", "Excellent": "0.1"})


C = node("FlightDelay", [("f", "Flight")], ["OnTime", "Minor", "Major"])
@item("r6-08", "ifany_ifall", C, [node("StormCell", [("r", "Region")], B)], {"Flight": 1, "Region": 4})
def f08(p, C=C):
    s = p["StormCell"]
    if allv(s, "false"):
        return T(C["states"], {"OnTime": "0.9", "Minor": "0.09", "Major": "0.01"})
    if allv(s, "true"):
        return T(C["states"], {"OnTime": "0.05", "Minor": "0.25", "Major": "0.7"})
    return T(C["states"], {"OnTime": "0.5", "Minor": "0.35", "Major": "0.15"})


# ---------------------------------------------------------------- counting thresholds
C = node("Evacuation", [("f", "Floor")], ["Hold", "Prepare", "Evacuate"])
@item("r6-09", "counting", C, [node("SmokeDetected", [("d", "Detector")], B)], {"Floor": 1, "Detector": 4})
def f09(p, C=C):
    n = cnt(p["SmokeDetected"], "true")
    if n == 0:
        return T(C["states"], {"Hold": "0.97", "Prepare": "0.03"})
    if n == 1:
        return T(C["states"], {"Hold": "0.6", "Prepare": "0.35", "Evacuate": "0.05"})
    if n == 2:
        return T(C["states"], {"Hold": "0.25", "Prepare": "0.45", "Evacuate": "0.3"})
    return T(C["states"], {"Hold": "0.05", "Prepare": "0.25", "Evacuate": "0.7"})


C = node("PowerOutage", [("s", "Substation")], B)
@item("r6-10", "counting", C, [node("LineDown", [("l", "Line")], B), node("Overloaded", [("l", "Line")], B)],
      {"Substation": 1, "Line": 3})
def f10(p, C=C):
    n = sum(1 for a, b in zip(p["LineDown"], p["Overloaded"]) if a == "true" and b == "true")
    pt = {0: "0.02", 1: "0.3"}.get(n, "0.8")
    return T(B, {"true": pt, "false": D("1") - D(pt)})


C = node("VoteOutcome", [("m", "Meeting")], ["Valid", "Contested", "Void"])
@item("r6-11", "counting", C, [node("Present", [("b", "Member")], B)], {"Meeting": 1, "Member": 5})
def f11(p, C=C):
    n = cnt(p["Present"], "true")
    if n >= 4:
        return T(C["states"], {"Valid": "1"})
    if n == 3:
        return T(C["states"], {"Valid": "0.8", "Contested": "0.2"})
    if n == 2:
        return T(C["states"], {"Contested": "0.5", "Void": "0.5"})
    return T(C["states"], {"Void": "1"})


C = node("Rework", [("j", "Job")], B)
@item("r6-12", "counting", C, [node("DefectFound", [("c", "Check")], B)], {"Job": 1, "Check": 4})
def f12(p, C=C):
    pt = D("0.05") + D("0.2") * cnt(p["DefectFound"], "true")
    return T(B, {"true": pt, "false": D("1") - pt})


C = node("Decision", [("p", "Paper")], ["Accept", "Revise", "Reject"])
@item("r6-13", "counting", C, [node("ReviewerLikes", [("r", "Reviewer")], B)], {"Paper": 1, "Reviewer": 3})
def f13(p, C=C):
    n = cnt(p["ReviewerLikes"], "true")
    if n == 3:
        return T(C["states"], {"Accept": "0.8", "Revise": "0.2"})
    if n == 2:
        return T(C["states"], {"Accept": "0.3", "Revise": "0.5", "Reject": "0.2"})
    if n == 1:
        return T(C["states"], {"Accept": "0.05", "Revise": "0.35", "Reject": "0.6"})
    return T(C["states"], {"Revise": "0.1", "Reject": "0.9"})


C = node("SiteAlert", [("z", "Site")], ["Calm", "Watch", "Alarm"])
@item("r6-14", "counting", C, [node("MotionCam", [("c", "Camera")], B), node("DoorOpen", [("d", "Door")], B)],
      {"Site": 1, "Camera": 3, "Door": 2})
def f14(p, C=C):
    t = cnt(p["MotionCam"], "true") + cnt(p["DoorOpen"], "true")
    if t == 0:
        return T(C["states"], {"Calm": "0.95", "Watch": "0.05"})
    if t <= 2:
        return T(C["states"], {"Calm": "0.3", "Watch": "0.5", "Alarm": "0.2"})
    return T(C["states"], {"Calm": "0.05", "Watch": "0.35", "Alarm": "0.6"})


# ---------------------------------------------------------------- min / max / ordered comparison
WH = ["Calm", "Moderate", "High", "Extreme"]
C = node("TsunamiWarning", [("c", "Coast")], ["None", "Advisory", "Watch", "Warning"])
@item("r6-15", "minmax_ordered", C, [node("WaveHeight", [("g", "Gauge")], WH)], {"Coast": 1, "Gauge": 3})
def f15(p, C=C):
    m = max(WH.index(x) for x in p["WaveHeight"])
    return T(C["states"], [{"None": "1"}, {"None": "0.8", "Advisory": "0.2"},
                           {"Advisory": "0.5", "Watch": "0.4", "Warning": "0.1"},
                           {"Watch": "0.3", "Warning": "0.7"}][m])


MS = ["Missed", "Late", "OnTrack", "Early"]
C = node("ProjectHealth", [("p", "Project")], ["Red", "Amber", "Green"])
@item("r6-16", "minmax_ordered", C, [node("MilestoneStatus", [("m", "Milestone")], MS)], {"Project": 1, "Milestone": 3})
def f16(p, C=C):
    m = min(MS.index(x) for x in p["MilestoneStatus"])
    return T(C["states"], [{"Red": "0.9", "Amber": "0.1"}, {"Red": "0.3", "Amber": "0.6", "Green": "0.1"},
                           {"Amber": "0.1", "Green": "0.9"}, {"Green": "1"}][m])


LMH = ["Low", "Medium", "High"]
C = node("MarginCall", [("a", "Account")], B)
@item("r6-17", "minmax_ordered", C, [node("Collateral", [("a", "Account")], LMH), node("Exposure", [("a", "Account")], LMH)],
      {"Account": 1})
def f17(p, C=C):
    c, e = LMH.index(p["Collateral"][0]), LMH.index(p["Exposure"][0])
    pt = "0.8" if e > c else ("0.25" if e == c else "0.02")
    return T(B, {"true": pt, "false": D("1") - D(pt)})


RT = ["One", "Two", "Three", "Four", "Five"]
C = node("ReviewConflict", [("p", "Paper")], ["Low", "High"])
@item("r6-18", "minmax_ordered", C, [node("Rating", [("r", "Rater")], RT)], {"Paper": 1, "Rater": 3})
def f18(p, C=C):
    ix = [RT.index(x) for x in p["Rating"]]
    lo, hi = min(ix), max(ix)
    if lo <= 1 and hi >= 3:
        ph = "0.85"
    elif hi <= 1 or lo >= 3:
        ph = "0.05"
    else:
        ph = "0.3"
    return T(C["states"], {"High": ph, "Low": D("1") - D(ph)})


# ---------------------------------------------------------------- nested conditions over several parents
C = node("LoanDefault", [("a", "Applicant")], B)
@item("r6-19", "nested", C, [node("Employed", [("a", "Applicant")], B), node("LatePayment", [("m", "Month")], B),
                             node("Collateral", [("a", "Applicant")], ["None", "Partial", "Full"])],
      {"Applicant": 1, "Month": 3})
def f19(p, C=C):
    late = anyv(p["LatePayment"], "true")
    if p["Employed"][0] == "false":
        pt = "0.6" if late else "0.25"
    else:
        pt = {True: {"None": "0.35", "Partial": "0.2", "Full": "0.1"},
              False: {"None": "0.06", "Partial": "0.03", "Full": "0.01"}}[late][p["Collateral"][0]]
    return T(B, {"true": pt, "false": D("1") - D(pt)})


C = node("TreatmentPlan", [("p", "Patient")], ["Observe", "Medicate", "Operate"])
@item("r6-20", "nested", C, [node("Severity", [("p", "Patient")], ["Mild", "Moderate", "Severe"]),
                             node("AgeGroup", [("p", "Patient")], ["Child", "Adult", "Senior"]),
                             node("Comorbidity", [("c", "Condition")], B)], {"Patient": 1, "Condition": 3})
def f20(p, C=C):
    sev, age, co = p["Severity"][0], p["AgeGroup"][0], anyv(p["Comorbidity"], "true")
    if sev == "Severe":
        if age == "Senior" or co:
            return T(C["states"], {"Observe": "0.1", "Medicate": "0.6", "Operate": "0.3"})
        return T(C["states"], {"Observe": "0.05", "Medicate": "0.25", "Operate": "0.7"})
    if sev == "Moderate":
        if co:
            return T(C["states"], {"Observe": "0.1", "Medicate": "0.8", "Operate": "0.1"})
        if age == "Child":
            return T(C["states"], {"Observe": "0.6", "Medicate": "0.4"})
        return T(C["states"], {"Observe": "0.35", "Medicate": "0.6", "Operate": "0.05"})
    if age == "Senior" and co:
        return T(C["states"], {"Observe": "0.6", "Medicate": "0.4"})
    return T(C["states"], {"Observe": "0.95", "Medicate": "0.05"})


C = node("ShipmentRisk", [("s", "Shipment")], ["Low", "Medium", "High"])
@item("r6-21", "nested", C, [node("RouteZone", [("s", "Shipment")], ["Safe", "Contested", "Hostile"]),
                             node("CheckpointPassed", [("c", "Checkpoint")], B),
                             node("Escorted", [("s", "Shipment")], B)], {"Shipment": 1, "Checkpoint": 3})
def f21(p, C=C):
    z, esc, allp = p["RouteZone"][0], p["Escorted"][0] == "true", allv(p["CheckpointPassed"], "true")
    S = C["states"]
    if z == "Hostile":
        return T(S, {"Medium": "0.5", "High": "0.5"} if esc else {"Medium": "0.1", "High": "0.9"})
    if z == "Contested":
        if allp:
            return T(S, {"Low": "0.4", "Medium": "0.5", "High": "0.1"})
        return T(S, {"Medium": "0.5", "High": "0.5"} if esc else {"Medium": "0.2", "High": "0.8"})
    if allp:
        return T(S, {"Low": "0.9", "Medium": "0.1"})
    return T(S, {"Low": "0.6", "Medium": "0.35", "High": "0.05"})


C = node("SiteSecure", [("b", "Building")], B)
@item("r6-22", "nested", C, [node("GuardCheck", [("r", "Room"), ("g", "Guard")], B)], {"Building": 1, "Room": 3, "Guard": 2})
def f22(p, C=C):
    g = p["GuardCheck"]  # flat, room slowest, 2 guards per room
    rooms = [g[i * 2:(i + 1) * 2] for i in range(3)]
    if all(any(x == "true" for x in r) for r in rooms):
        pt = "0.95"
    elif all(x == "false" for x in g):
        pt = "0.01"
    else:
        pt = "0.2"
    return T(B, {"true": pt, "false": D("1") - D(pt)})


C = node("ControlMode", [("r", "Reactor")], ["Normal", "Throttle", "Scram"])
@item("r6-23", "nested", C, [node("CoreTemp", [("r", "Reactor")], ["Nominal", "Warm", "Hot", "Critical"]),
                             node("CoolantPump", [("p", "Pump")], ["Running", "Failed"]),
                             node("Override", [("r", "Reactor")], B)], {"Reactor": 1, "Pump": 3})
def f23(p, C=C):
    S = C["states"]
    temp, nf = p["CoreTemp"][0], cnt(p["CoolantPump"], "Failed")
    if p["Override"][0] == "true":
        return T(S, {"Normal": "1"})
    if temp == "Critical":
        return T(S, {"Scram": "1"})
    if temp == "Hot":
        if nf >= 2:
            return T(S, {"Throttle": "0.2", "Scram": "0.8"})
        if nf == 1:
            return T(S, {"Normal": "0.1", "Throttle": "0.7", "Scram": "0.2"})
        return T(S, {"Normal": "0.6", "Throttle": "0.4"})
    if nf >= 1:
        return T(S, {"Normal": "0.9", "Throttle": "0.1"})
    return T(S, {"Normal": "1"})


C = node("AuditPriority", [("f", "Firm")], ["Routine", "Elevated", "Urgent", "Immediate"])
@item("r6-24", "nested", C, [node("PriorFinding", [("f", "Firm")], ["None", "Minor", "Major"]),
                             node("Size", [("f", "Firm")], ["Small", "Large"]),
                             node("RedFlag", [("k", "Indicator")], B)], {"Firm": 1, "Indicator": 3})
def f24(p, C=C):
    S = C["states"]
    pf, size, fl = p["PriorFinding"][0], p["Size"][0], p["RedFlag"]
    some = anyv(fl, "true")
    if pf == "Major":
        if some:
            return T(S, {"Elevated": "0.1", "Urgent": "0.4", "Immediate": "0.5"})
        return T(S, {"Routine": "0.2", "Elevated": "0.5", "Urgent": "0.3"})
    if pf == "Minor":
        if size == "Large":
            if some:
                return T(S, {"Routine": "0.2", "Elevated": "0.4", "Urgent": "0.4"})
            return T(S, {"Routine": "0.7", "Elevated": "0.3"})
        if some:
            return T(S, {"Routine": "0.6", "Elevated": "0.4"})
        return T(S, {"Routine": "1"})
    if allv(fl, "true"):
        return T(S, {"Routine": "0.5", "Elevated": "0.5"})
    return T(S, {"Routine": "1"})


# ---------------------------------------------------------------- noisy-or with a leak
def nor_dist(leak, strengths):
    pt = noisy(leak, strengths)
    return T(B, {"true": pt, "false": D("1") - pt})


C = node("ServerOutage", [("c", "Cluster")], B)
@item("r6-25", "noisyor", C, [node("PowerSag", [("c", "Cluster")], B), node("NetworkLoss", [("c", "Cluster")], B),
                              node("DiskFault", [("c", "Cluster")], B)], {"Cluster": 1})
def f25(p, C=C):
    st = [s for s, n in (("0.35", "PowerSag"), ("0.25", "NetworkLoss"), ("0.15", "DiskFault")) if p[n][0] == "true"]
    return nor_dist("0.03", st)


C = node("Wildfire", [("f", "Forest")], B)
@item("r6-26", "noisyor", C, [node("LightningStrike", [("s", "Storm")], B), node("CampfireLeft", [("f", "Forest")], B)],
      {"Forest": 1, "Storm": 3})
def f26(p, C=C):
    st = ["0.2"] * cnt(p["LightningStrike"], "true") + (["0.15"] if p["CampfireLeft"][0] == "true" else [])
    return nor_dist("0.01", st)


C = node("Infection", [("p", "Patient")], B)
@item("r6-27", "noisyor", C, [node("WoundExposed", [("w", "Wound")], B), node("LineInserted", [("k", "Catheter")], B)],
      {"Patient": 1, "Wound": 2, "Catheter": 2})
def f27(p, C=C):
    st = ["0.3"] * cnt(p["WoundExposed"], "true") + ["0.2"] * cnt(p["LineInserted"], "true")
    return nor_dist("0.02", st)


# ---------------------------------------------------------------- controls
C = node("DailyDemand", [("s", "Store")], ["Low", "Normal", "High", "Peak"])
@item("r6-28", "control", C, [], {"Store": 1})
def f28(p, C=C):
    return T(C["states"], {"Low": "0.2", "Normal": "0.5", "High": "0.25", "Peak": "0.05"})


C = node("Germination", [("p", "Plot")], ["Fail", "Partial", "Full"])
@item("r6-29", "control", C, [node("SoilMoisture", [("p", "Plot")], ["Dry", "Moist", "Wet"])], {"Plot": 1})
def f29(p, C=C):
    return T(C["states"], {"Dry": {"Fail": "0.7", "Partial": "0.25", "Full": "0.05"},
                           "Moist": {"Fail": "0.1", "Partial": "0.3", "Full": "0.6"},
                           "Wet": {"Fail": "0.35", "Partial": "0.4", "Full": "0.25"}}[p["SoilMoisture"][0]])


C = node("Escalate", [("t", "Ticket")], B)
@item("r6-30", "control", C, [node("Priority", [("t", "Ticket")], ["Low", "Medium", "High", "Urgent"])], {"Ticket": 1})
def f30(p, C=C):
    pt = {"Low": "0.02", "Medium": "0.1", "High": "0.45", "Urgent": "0.9"}[p["Priority"][0]]
    return T(B, {"true": pt, "false": D("1") - D(pt)})


# ---------------------------------------------------------------- machinery
def entities(typ, n):
    return [f"{typ}{k}" for k in range(1, n + 1)]


def parent_instances(it, par):
    """List of (bindings dict var->entity, label) for one parent, in canonical instance order."""
    child_vars = {v for v, _ in it["child"]["args"]}
    ranges = []
    for v, t in par["args"]:
        ranges.append([(v, e) for e in (entities(t, 1) if v in child_vars else entities(t, it["grounding"][t]))])
    out = []
    for combo in itertools.product(*ranges):
        out.append((dict(combo), f"{par['name']}({', '.join(e for _, e in combo)})"))
    return out


NOT_EXPRESSIBLE_TODAY = {
    "r6-22": "needs a for-all over rooms of an exists over guards (alternating quantifiers over two ordinary "
             "variables); an if-clause tests each combination of parent instances on its own and can't nest a "
             "per-room any inside an all, and counting combinations can't recover per-room coverage",
}


def build():
    tables = {}
    for it in ITEMS:
        pars = it["parents"]
        inst = [parent_instances(it, q) for q in pars]
        labels = [lab for q in inst for _, lab in q]
        spaces = []
        for q, ins in zip(pars, inst):
            spaces += [q["states"]] * len(ins)
        rows = []
        for combo in itertools.product(*spaces):
            p, k = {}, 0
            for q, ins in zip(pars, inst):
                p[q["name"]] = list(combo[k:k + len(ins)])
                k += len(ins)
            dist = it["fn"](p)
            assert list(dist.keys()) == it["child"]["states"]
            assert abs(float(sum(dist.values())) - 1) <= 1e-12 and sum(dist.values()) == D("1")
            rows.append({"parents": list(combo), "dist": {s: float(v) for s, v in dist.items()}})
        n = 1
        for sp in spaces:
            n *= len(sp)
        assert len(rows) == n <= 4096, (it["id"], len(rows), n)
        tables[it["id"]] = {
            "category": it["category"],
            "child": it["child"]["name"],
            "child_states": it["child"]["states"],
            "parent_instances": labels,
            "parent_instance_states": spaces,
            "rule": "rows in itertools.product order over parent instances (parents in context order, instances in "
                    "entity order, first instance varying slowest), states in declared order",
            "expressible_today": it["id"] not in NOT_EXPRESSIBLE_TODAY,
            "not_expressible_today_reason": NOT_EXPRESSIBLE_TODAY.get(it["id"]),
            "n_rows": n,
            "rows": rows,
        }
    return tables


if __name__ == "__main__":
    t = build()
    assert len(t) == 30
    with open(os.path.join(HERE, "tables.json"), "w") as fh:
        json.dump(t, fh, indent=1)
        fh.write("\n")
    from collections import Counter
    print(Counter(v["category"] for v in t.values()))
    print({k: v["n_rows"] for k, v in t.items()})

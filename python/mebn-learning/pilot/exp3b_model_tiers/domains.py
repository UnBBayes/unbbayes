"""Four small named domains for experiment 3, written by hand BEFORE any model was queried.

Each has three entity types (sizes s, 3s and 9s), functional relations, attributes with a short
description, and a "plausible" true structure: for each attribute, the slots it depends on.
A slot is (path, attribute, aggregator); a path is a list of (relation, forward?) steps.

None of these is a published benchmark. The plausible structures follow common sense on
purpose (they are what a language model should find easy), and the experiment pairs each one
with random "twins" that keep the names and break the common sense.
"""

F, B = True, False  # forward (to one entity) / backward (to many)

DOMAINS = {
    "fleet": dict(
        description="A company's vehicle fleet: depots, the vehicles based at them, and repair jobs.",
        types=[("Depot", "a maintenance depot"), ("Vehicle", "a vehicle of the fleet"), ("Repair", "one repair job")],
        fks=[
            ("homeDepot", "Vehicle", "Depot", "the home depot of {x}", "the vehicles based at {x}"),
            ("repairedVehicle", "Repair", "Vehicle", "the vehicle repaired in {x}", "the repair jobs on {x}"),
            ("performedAt", "Repair", "Depot", "the depot where {x} was performed", "the repair jobs performed at {x}"),
        ],
        attrs=[
            ("ToolingLevel", "Depot", ["basic", "advanced"], "how well equipped the depot's workshop is"),
            ("Workload", "Depot", ["low", "high"], "how heavily the depot's vehicles are scheduled"),
            ("AgeBand", "Vehicle", ["new", "old"], "the age of the vehicle"),
            ("UsageIntensity", "Vehicle", ["light", "heavy"], "how hard the vehicle is driven"),
            ("BreakdownProne", "Vehicle", ["no", "yes"], "whether the vehicle tends to break down"),
            ("Severity", "Repair", ["minor", "major"], "how serious the fault repaired was"),
            ("PartsDelayed", "Repair", ["no", "yes"], "whether spare parts arrived late for the job"),
            ("Duration", "Repair", ["short", "long"], "how long the repair job took"),
            ("ReworkNeeded", "Repair", ["no", "yes"], "whether the job had to be redone"),
            ("Retired", "Vehicle", ["no", "yes"], "whether the vehicle was taken out of service"),
            ("Backlog", "Depot", ["low", "high"], "whether the depot has a queue of unfinished jobs"),
        ],
        truth={
            "UsageIntensity": [([("homeDepot", F)], "Workload", ("VALUE",))],
            "BreakdownProne": [([], "AgeBand", ("VALUE",)), ([], "UsageIntensity", ("VALUE",))],
            "Severity": [([("repairedVehicle", F)], "BreakdownProne", ("VALUE",))],
            "PartsDelayed": [([("repairedVehicle", F)], "AgeBand", ("VALUE",))],
            "Duration": [([], "Severity", ("VALUE",)), ([], "PartsDelayed", ("VALUE",))],
            "ReworkNeeded": [([("performedAt", F)], "ToolingLevel", ("VALUE",)), ([], "Severity", ("VALUE",))],
            "Retired": [([("repairedVehicle", B)], "Severity", ("ANY", 1)), ([], "AgeBand", ("VALUE",))],
            "Backlog": [([("performedAt", B)], "Duration", ("MODE",))],
        },
    ),
    "procurement": dict(
        description="Public procurement (synthetic): agencies that buy, suppliers that bid, and awarded contracts.",
        types=[("Agency", "a public agency that buys"), ("Supplier", "a company that bids"), ("Contract", "one awarded contract")],
        fks=[
            ("buyer", "Contract", "Agency", "the agency that awarded {x}", "the contracts awarded by {x}"),
            ("winner", "Contract", "Supplier", "the supplier that won {x}", "the contracts won by {x}"),
            ("registeredWith", "Supplier", "Agency", "the agency where {x} is registered as a vendor", "the suppliers registered with {x}"),
        ],
        attrs=[
            ("OversightStrength", "Agency", ["weak", "strong"], "how strong the agency's internal controls are"),
            ("BudgetPressure", "Agency", ["low", "high"], "whether the agency must spend its budget quickly"),
            ("MarketShare", "Supplier", ["small", "large"], "the supplier's share of its market"),
            ("PoliticallyConnected", "Supplier", ["no", "yes"], "whether the supplier has political ties"),
            ("ShortDeadline", "Contract", ["no", "yes"], "whether the time to submit bids was unusually short"),
            ("SingleBidder", "Contract", ["no", "yes"], "whether only one bid was received"),
            ("PriceOverrun", "Contract", ["no", "yes"], "whether the final price exceeded the estimate"),
            ("Amended", "Contract", ["no", "yes"], "whether the contract was amended after award"),
            ("PastSanction", "Supplier", ["no", "yes"], "whether the supplier was later sanctioned"),
            ("AuditFinding", "Agency", ["no", "yes"], "whether an audit of the agency reported irregularities"),
        ],
        truth={
            "ShortDeadline": [([("buyer", F)], "BudgetPressure", ("VALUE",)), ([("buyer", F)], "OversightStrength", ("VALUE",))],
            "SingleBidder": [([], "ShortDeadline", ("VALUE",)), ([("winner", F)], "MarketShare", ("VALUE",))],
            "PriceOverrun": [([], "SingleBidder", ("VALUE",)), ([("winner", F)], "PoliticallyConnected", ("VALUE",))],
            "Amended": [([], "PriceOverrun", ("VALUE",))],
            "PastSanction": [([("winner", B)], "PriceOverrun", ("ANY", 1))],
            "AuditFinding": [([("buyer", B)], "Amended", ("MODE",)), ([], "OversightStrength", ("VALUE",))],
        },
    ),
    "opensource": dict(
        description="Open-source software: maintaining organisations, their repositories, and pull requests.",
        types=[("Org", "an organisation that maintains software"), ("Repo", "a code repository"), ("PullRequest", "one proposed change")],
        fks=[
            ("maintainedBy", "Repo", "Org", "the organisation that maintains {x}", "the repositories maintained by {x}"),
            ("targetRepo", "PullRequest", "Repo", "the repository {x} was sent to", "the pull requests sent to {x}"),
            ("sponsoredBy", "PullRequest", "Org", "the organisation that employs the author of {x}", "the pull requests written by employees of {x}"),
        ],
        attrs=[
            ("Funding", "Org", ["volunteer", "sponsored"], "whether the organisation has paid maintainers"),
            ("ReviewPolicy", "Org", ["lenient", "strict"], "how demanding the organisation's code review rules are"),
            ("Popularity", "Repo", ["niche", "popular"], "how widely the repository is used"),
            ("TestCoverage", "Repo", ["low", "high"], "how much of the code is covered by tests"),
            ("ChangeSize", "PullRequest", ["small", "large"], "how many lines the pull request changes"),
            ("FromNewcomer", "PullRequest", ["no", "yes"], "whether the author had never contributed before"),
            ("CIFailed", "PullRequest", ["no", "yes"], "whether the automated checks failed on first run"),
            ("ReviewRounds", "PullRequest", ["one", "many"], "how many rounds of review it took"),
            ("Merged", "PullRequest", ["no", "yes"], "whether the pull request was accepted"),
            ("ReleaseCadence", "Repo", ["slow", "fast"], "how often the repository ships a release"),
        ],
        truth={
            "TestCoverage": [([("maintainedBy", F)], "ReviewPolicy", ("VALUE",)), ([("maintainedBy", F)], "Funding", ("VALUE",))],
            "FromNewcomer": [([("targetRepo", F)], "Popularity", ("VALUE",))],
            "CIFailed": [([], "ChangeSize", ("VALUE",)), ([("targetRepo", F)], "TestCoverage", ("VALUE",))],
            "ReviewRounds": [([], "ChangeSize", ("VALUE",)), ([("targetRepo", F), ("maintainedBy", F)], "ReviewPolicy", ("VALUE",))],
            "Merged": [([], "CIFailed", ("VALUE",)), ([], "FromNewcomer", ("VALUE",))],
            "ReleaseCadence": [([("targetRepo", B)], "Merged", ("MODE",)), ([("maintainedBy", F)], "Funding", ("VALUE",))],
        },
    ),
    "portcalls": dict(
        description="Shipping: ports, vessels, and the calls vessels make at ports, with port-state inspections.",
        types=[("Port", "a sea port"), ("Vessel", "a merchant ship"), ("PortCall", "one visit of a vessel to a port")],
        fks=[
            ("callingVessel", "PortCall", "Vessel", "the vessel that made {x}", "the port calls made by {x}"),
            ("atPort", "PortCall", "Port", "the port where {x} took place", "the port calls at {x}"),
            ("homePort", "Vessel", "Port", "the home port of {x}", "the vessels whose home port is {x}"),
        ],
        attrs=[
            ("InspectionRegime", "Port", ["lax", "strict"], "how rigorous the port's inspection authority is"),
            ("Congestion", "Port", ["low", "high"], "how busy the port is"),
            ("FlagRisk", "Vessel", ["low", "high"], "whether the vessel's flag state is on a risk list"),
            ("AgeBand", "Vessel", ["new", "old"], "the age of the vessel"),
            ("OwnershipOpaque", "Vessel", ["no", "yes"], "whether the vessel's real owner is hard to identify"),
            ("DocsIncomplete", "PortCall", ["no", "yes"], "whether the vessel's papers were incomplete at this call"),
            ("Inspected", "PortCall", ["no", "yes"], "whether the vessel was inspected during this call"),
            ("DeficiencyFound", "PortCall", ["no", "yes"], "whether a safety deficiency was recorded at this call"),
            ("StayExtended", "PortCall", ["no", "yes"], "whether the vessel stayed longer than planned"),
            ("Detained", "Vessel", ["no", "yes"], "whether the vessel has ever been detained"),
        ],
        truth={
            "OwnershipOpaque": [([], "FlagRisk", ("VALUE",))],
            "DocsIncomplete": [([("callingVessel", F)], "OwnershipOpaque", ("VALUE",))],
            "Inspected": [([("atPort", F)], "InspectionRegime", ("VALUE",)), ([("callingVessel", F)], "FlagRisk", ("VALUE",))],
            "DeficiencyFound": [([], "Inspected", ("VALUE",)), ([("callingVessel", F)], "AgeBand", ("VALUE",))],
            "StayExtended": [([], "DeficiencyFound", ("VALUE",)), ([("atPort", F)], "Congestion", ("VALUE",))],
            "Detained": [([("callingVessel", B)], "DeficiencyFound", ("ANY", 1))],
        },
    ),
}

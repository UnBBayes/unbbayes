package unbbayes.prs.mebn.prowl2.procurement;

import java.util.List;
import java.util.Locale;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * Builds the "Procurement red flags" MTheory of issue #1983: a demonstration of what MEBN can say about public
 * procurement, bigger and more uncertain than the hand-built Fraud in Public Procurement model. Every probability
 * here is an illustrative value chosen by the builder, not a result and not an assessment of any real organisation.
 *
 * <p>Layout: eight entity types; 19 random variables in 11 modelling MFrags (the research lead's design), plus one
 * invented helper ({@code ControlsSecond}, a copy of {@code Controls}), plus the fact relations the context nodes
 * read ({@code Previous}, {@code MarketOf}, ...), each in an MFrag of its own.</p>
 *
 * <p>Workarounds, removable once the engine bugs are fixed: {@code RivalPair} and {@code InLot} replace {@code TendererOf}
 * and {@code LotOf} because two same-type variables bound by separate context nodes are paired wrongly (issue 2192);
 * {@code ControlsSecond} avoids two inputs of one resident node on one node (issue 2086).</p>
 */
public final class ProcurementRedFlagsBuilder {

	public static final String NAME = "ProcurementRedFlags";

	private final MTheoryDsl d = new MTheoryDsl(NAME);
	private int inputs = 0;
	private List<String> priceStates;

	// the fact relations (their values are findings, not random)
	private ResidentNode previous, marketOf, periodOf, procedureOf, buyerOf, inLot, rivalPair, namedIn, candidatePair;
	// the random variables
	private ResidentNode fewSuppliers, cartelActive, steers, controls, controlsSecond, recordedOwner, sameOrganisation,
			nameMatch, related, sharesAddress, registerLink, collusion, singleBidder, procedureType, shortTenderPeriod,
			turnDue, coverBid, priceBand, awarded, contractState;


	/** What the file says about itself: its purpose, its limits, and every probability in it. */
	static final String DESCRIPTION = String.join("\n",
			"Procurement red flags: a demonstration MTheory (UnBBayes issue 1983), built by ProcurementRedFlagsBuilder.",
			"It shows how MEBN can express the red flags of public procurement over time. It is not a model of any real organisation, "
					+ "and nobody should read an answer from it as an assessment of one. Every probability below is an illustrative value "
					+ "chosen by the builder, not a result.",
			"Structure: 8 entity types, 19 random variables in 11 modelling MFrags, one invented helper (ControlsSecond, a copy of "
					+ "Controls that lets Related read it once for each organisation), and the fact relations that context nodes read "
					+ "(Previous, MarketOf, PeriodOf, ProcedureOf, BuyerOf, InLot, RivalPair, NamedIn, CandidatePair), each in an MFrag of its own. "
					+ "Time is the entity type Period with the function Previous(q): CartelActive, Steers and ContractState depend on their "
					+ "value in the previous period. The facts (which lot belongs to which market, the periods and their order, and so on) are "
					+ "findings supplied with a query; Previous of the first period is itself, which stops the recursion.",
			"Hidden on real data (never observed): CartelActive, Steers, Collusion, CoverBid, Related, Controls and SameOrganisation.",
			"Limits: (1) The winner rule is unchecked. A winner chosen among the tenders of a lot, WinnerOf(l), cannot be written as a "
					+ "local distribution for a lot with a varying number of tenders, so each tender has Awarded(k), true or false, and "
					+ "exactly one winner per lot is NOT enforced, and the model loses the demonstration of reference uncertainty (a variable "
					+ "whose value is an entity). ContractState reads Awarded(k) and PriceBand(k) of the tenders of its lot, not the price band "
					+ "of a winner chosen by WinnerOf. (2) Collusion is a noisy-or of three causes (an active cartel, a buyer that "
					+ "steers awards, two related tenderers) written as its table of eight rows, with a leak; it is not the linear MIN form. "
					+ "(3) SameOrganisation is a variable only: two records of one organisation are not merged. (4) Workarounds for engine bugs, removable once they are fixed: RivalPair(l, o1, o2) and InLot(k, l) stand in for "
					+ "LotOf and TendererOf, because two variables of one type that separate context nodes enumerate are paired wrongly "
					+ "(UnBBayes issue 2192); ControlsSecond, the copy of Controls, avoids two inputs of one resident node on one node "
					+ "(issue 2086).",
			"Illustrative numbers. FewSuppliers true 0.30. CartelActive: 0.90 if active in the previous period, else 0.15 with few "
					+ "suppliers or 0.03 without. Steers: 0.85 if steering before, else 0.05. Controls true 0.10; RecordedOwner true 0.95 "
					+ "given control, 0.04 without. SameOrganisation true 0.05; NameMatch Exact/Close/Different 0.60/0.30/0.10 if the "
					+ "same, 0.02/0.08/0.90 if not. Related true 0.92 if one person controls both, else 0.02; SharesAddress 0.90 if the "
					+ "same organisation, else 0.50 if related, else 0.04; RegisterLink 0.60 if related, else 0.03. Collusion: leak 0.02 "
					+ "and cause strengths 0.60 (cartel), 0.35 (steering), 0.45 (related tenderers). ProcedureType Open/Restricted/"
					+ "Negotiated 0.60/0.30/0.10. SingleBidder given collusion 0.55/0.60/0.70 and without 0.10/0.20/0.35 by procedure type. "
					+ "ShortTenderPeriod 0.60 if any lot is rigged, else 0.15. TurnDue true 0.25. CoverBid true given collusion 0.70 if "
					+ "the turn is due, else 0.40; without collusion 0.05 or 0.02. PriceBand Low/Near/High 0.05/0.75/0.20 for a cover bid, "
					+ "0.30/0.40/0.30 otherwise. Awarded true 0.10 for a cover bid, else 0.50, 0.20, 0.05 for a low, near or high price. "
					+ "ContractState Running/Modified/Closed: Closed stays closed; after Modified 0.10/0.50/0.40; for a colluding lot whose "
					+ "awarded tender is low-priced 0.60/0.30/0.10; for a colluding lot 0.75/0.20/0.05; otherwise 0.85/0.10/0.05.");

	public MultiEntityBayesianNetwork build() {
		for (String t : new String[] { "Market", "Period", "Buyer", "Procedure", "Lot", "Tender", "Organisation", "Person" }) {
			d.type(t);
		}
		facts();
		cartel();
		buyer();
		control();
		identity();
		related();
		rigging();
		bidders();
		period();
		tender();
		award();
		contract();
		d.mebn.setDescription(DESCRIPTION);
		return d.mebn;
	}

	// ------------------------------------------------------------------------------------------ the facts

	private ResidentNode fact(String name, String target, String... varTypes) {
		MFrag m = d.mfrag(name + "_MF");
		OrdinaryVariable[] vars = new OrdinaryVariable[varTypes.length];
		for (int i = 0; i < vars.length; i++) {
			vars[i] = d.ov(m, varTypes[i].substring(0, 1).toLowerCase(Locale.ROOT) + (i == 0 ? "" : String.valueOf(i + 1)), varTypes[i]);
		}
		ResidentNode node = d.resident(m, name, vars);
		return target == null ? d.bool(node) : d.entity(node, target);
	}

	private void facts() {
		previous = fact("Previous", "Period", "Period");
		marketOf = fact("MarketOf", "Market", "Lot");
		periodOf = fact("PeriodOf", "Period", "Lot");
		procedureOf = fact("ProcedureOf", "Procedure", "Lot");
		buyerOf = fact("BuyerOf", "Buyer", "Procedure");
		inLot = fact("InLot", null, "Tender", "Lot"); // LotOf(k) = l as a true-or-false fact: a context node can then list the tenders of a lot
		// the organisations that tender for a lot, two at a time (TendererOf(k1), TendererOf(k2) with o1 <> o2 as one fact:
		// the engine pairs two variables of one type enumerated by separate context nodes wrongly: workaround for #2192, removable when fixed)
		rivalPair = fact("RivalPair", null, "Lot", "Organisation", "Organisation");
		namedIn = fact("NamedIn", null, "Person", "Organisation");
		candidatePair = fact("CandidatePair", null, "Organisation", "Organisation");
	}

	// ------------------------------------------------------------------------------------------ the 11 MFrags

	/** [bigger] [time] [hidden]: a cartel in a market persists from one period to the next. */
	private void cartel() {
		MFrag f = d.mfrag("Cartel_MF");
		OrdinaryVariable m = d.ov(f, "m", "Market"), q = d.ov(f, "q", "Period"), qPrev = d.ov(f, "qPrev", "Period");
		fewSuppliers = d.bool(d.resident(f, "FewSuppliers", m));
		fewSuppliers.setTableFunction(bool(0.30));
		cartelActive = d.bool(d.resident(f, "CartelActive", m, q));
		d.input(f, cartelActive, cartelActive, in("CartelActive"), m, qPrev);
		d.input(f, cartelActive, fewSuppliers, in("FewSuppliers"), m);
		d.ctxEquals(f, "Cartel_qPrev", qPrev, previous, q);
		cartelActive.setTableFunction("if any qPrev have ( CartelActive = true ) [ " + b(0.90) + " ] "
				+ "else if any m have ( FewSuppliers = true ) [ " + b(0.15) + " ] else [ " + b(0.03) + " ]");
	}

	/** [time] [hidden]: a buyer that steers awards keeps steering. */
	private void buyer() {
		MFrag f = d.mfrag("Buyer_MF");
		OrdinaryVariable b = d.ov(f, "b", "Buyer"), q = d.ov(f, "q", "Period"), qPrev = d.ov(f, "qPrev", "Period");
		steers = d.bool(d.resident(f, "Steers", b, q));
		d.input(f, steers, steers, in("Steers"), b, qPrev);
		d.ctxEquals(f, "Buyer_qPrev", qPrev, previous, q);
		steers.setTableFunction("if any qPrev have ( Steers = true ) [ " + b(0.85) + " ] else [ " + b(0.05) + " ]");
	}

	/** [bigger] [uncertain] [hidden]: who controls an organisation, and what the register records. */
	private void control() {
		MFrag f = d.mfrag("Control_MF");
		OrdinaryVariable h = d.ov(f, "h", "Person"), o = d.ov(f, "o", "Organisation");
		controls = d.bool(d.resident(f, "Controls", h, o));
		controls.setTableFunction(bool(0.10));
		// invented helper: a copy of Controls, so that Related can read it twice (once for each organisation); workaround for #2086, removable when fixed
		controlsSecond = d.bool(d.resident(f, "ControlsSecond", h, o));
		d.input(f, controlsSecond, controls, in("Controls"), h, o);
		controlsSecond.setTableFunction("if any h.o have ( Controls = true ) [ true = 1, false = 0 ] else [ true = 0, false = 1 ]");
		recordedOwner = d.bool(d.resident(f, "RecordedOwner", h, o));
		d.input(f, recordedOwner, controls, in("Controls"), h, o);
		d.ctxHolds(f, "Control_NamedIn", namedIn, h, o);
		recordedOwner.setTableFunction("if any h.o have ( Controls = true ) [ " + b(0.95) + " ] else [ " + b(0.04) + " ]");
	}

	/** [uncertain] [hidden]: two records may be one organisation (identity); merging them is not modelled. */
	private void identity() {
		MFrag f = d.mfrag("Identity_MF");
		OrdinaryVariable o1 = d.ov(f, "o1", "Organisation"), o2 = d.ov(f, "o2", "Organisation");
		sameOrganisation = d.bool(d.resident(f, "SameOrganisation", o1, o2));
		sameOrganisation.setTableFunction(bool(0.05));
		nameMatch = d.resident(f, "NameMatch", o1, o2);
		List<String> s = d.states(nameMatch, "Exact", "Close", "Different");
		d.input(f, nameMatch, sameOrganisation, in("SameOrganisation"), o1, o2);
		d.ctxHolds(f, "Identity_Candidate", candidatePair, o1, o2);
		d.ctxDifferent(f, "Identity_Distinct", o1, o2);
		nameMatch.setTableFunction("if any o1.o2 have ( SameOrganisation = true ) [ " + s.get(0) + " = 0.60, " + s.get(1) + " = 0.30, "
				+ s.get(2) + " = 0.10 ] else [ " + s.get(0) + " = 0.02, " + s.get(1) + " = 0.08, " + s.get(2) + " = 0.90 ]");
	}

	/** [orig] [uncertain] [hidden]: two firms are related when one person controls both; the findings follow. */
	private void related() {
		MFrag f = d.mfrag("Related_MF");
		OrdinaryVariable o1 = d.ov(f, "o1", "Organisation"), o2 = d.ov(f, "o2", "Organisation"), h = d.ov(f, "h", "Person");
		related = d.bool(d.resident(f, "Related", o1, o2));
		d.input(f, related, controls, in("Controls"), h, o1);
		d.input(f, related, controlsSecond, in("ControlsSecond"), h, o2);
		d.ctxHolds(f, "Related_Candidate", candidatePair, o1, o2);
		d.ctxDifferent(f, "Related_Distinct", o1, o2);
		d.ctxHolds(f, "Related_NamedIn1", namedIn, h, o1);
		d.ctxHolds(f, "Related_NamedIn2", namedIn, h, o2);
		related.setTableFunction("if any h have ( Controls = true & ControlsSecond = true ) [ " + b(0.92) + " ] else [ " + b(0.02) + " ]");
		sharesAddress = d.bool(d.resident(f, "SharesAddress", o1, o2));
		d.input(f, sharesAddress, related, in("Related"), o1, o2);
		d.input(f, sharesAddress, sameOrganisation, in("SameOrganisation"), o1, o2);
		sharesAddress.setTableFunction("if any o1.o2 have ( SameOrganisation = true ) [ " + b(0.90) + " ] "
				+ "else if any o1.o2 have ( Related = true ) [ " + b(0.50) + " ] else [ " + b(0.04) + " ]");
		registerLink = d.bool(d.resident(f, "RegisterLink", o1, o2));
		d.input(f, registerLink, related, in("Related"), o1, o2);
		registerLink.setTableFunction("if any o1.o2 have ( Related = true ) [ " + b(0.60) + " ] else [ " + b(0.03) + " ]");
	}

	/** [orig] [hidden]: competition for a lot is compromised: a noisy-or (a table) of three causes. */
	private void rigging() {
		MFrag f = d.mfrag("Rigging_MF");
		OrdinaryVariable l = d.ov(f, "l", "Lot"), m = d.ov(f, "m", "Market"), q = d.ov(f, "q", "Period"),
				p = d.ov(f, "p", "Procedure"), bu = d.ov(f, "b", "Buyer"), o1 = d.ov(f, "o1", "Organisation"), o2 = d.ov(f, "o2", "Organisation");
		collusion = d.bool(d.resident(f, "Collusion", l));
		d.input(f, collusion, cartelActive, in("CartelActive"), m, q);
		d.input(f, collusion, steers, in("Steers"), bu, q);
		d.input(f, collusion, related, in("Related"), o1, o2);
		d.ctxEquals(f, "Rig_Market", m, marketOf, l);
		d.ctxEquals(f, "Rig_Period", q, periodOf, l);
		d.ctxEquals(f, "Rig_Procedure", p, procedureOf, l);
		d.ctxEquals(f, "Rig_Buyer", bu, buyerOf, p);
		d.ctxHolds(f, "Rig_Rivals", rivalPair, l, o1, o2);
		// noisy-or of three causes with a leak, written as the eight rows of its table (not the linear MIN form)
		collusion.setTableFunction(
				"if any m.q have ( CartelActive = true ) [ " + "if any b.q have ( Steers = true ) [ "
						+ "if any o1.o2 have ( Related = true ) [ " + b(noisyOr(true, true, true)) + " ] else [ " + b(noisyOr(true, true, false)) + " ] ] else [ "
						+ "if any o1.o2 have ( Related = true ) [ " + b(noisyOr(true, false, true)) + " ] else [ " + b(noisyOr(true, false, false)) + " ] ] ] else [ "
						+ "if any b.q have ( Steers = true ) [ "
						+ "if any o1.o2 have ( Related = true ) [ " + b(noisyOr(false, true, true)) + " ] else [ " + b(noisyOr(false, true, false)) + " ] ] else [ "
						+ "if any o1.o2 have ( Related = true ) [ " + b(noisyOr(false, false, true)) + " ] else [ " + b(noisyOr(false, false, false)) + " ] ] ]");
	}

	static final double LEAK = 0.02, P_CARTEL = 0.60, P_STEERS = 0.35, P_RELATED = 0.45;

	/** The noisy-or: 1 - (1 - leak) * product of (1 - p) over the causes that are on. */
	static double noisyOr(boolean cartel, boolean steers, boolean related) {
		double off = 1 - LEAK;
		if (cartel) {
			off *= 1 - P_CARTEL;
		}
		if (steers) {
			off *= 1 - P_STEERS;
		}
		if (related) {
			off *= 1 - P_RELATED;
		}
		return 1 - off;
	}

	/** [orig] [bigger]: one bidder is likelier under collusion, and more so in negotiated procedures. */
	private void bidders() {
		MFrag f = d.mfrag("Bidders_MF");
		OrdinaryVariable l = d.ov(f, "l", "Lot"), p = d.ov(f, "p", "Procedure");
		procedureType = d.resident(f, "ProcedureType", p);
		List<String> t = d.states(procedureType, "Open", "Restricted", "Negotiated");
		procedureType.setTableFunction("[ " + t.get(0) + " = 0.60, " + t.get(1) + " = 0.30, " + t.get(2) + " = 0.10 ]");
		singleBidder = d.bool(d.resident(f, "SingleBidder", l));
		d.input(f, singleBidder, collusion, in("Collusion"), l);
		d.input(f, singleBidder, procedureType, in("ProcedureType"), p);
		d.ctxEquals(f, "Bid_Procedure", p, procedureOf, l);
		singleBidder.setTableFunction("if any l have ( Collusion = true ) [ "
				+ "if any p have ( ProcedureType = " + t.get(0) + " ) [ " + b(0.55) + " ] else if any p have ( ProcedureType = " + t.get(1)
				+ " ) [ " + b(0.60) + " ] else [ " + b(0.70) + " ] ] else [ "
				+ "if any p have ( ProcedureType = " + t.get(0) + " ) [ " + b(0.10) + " ] else if any p have ( ProcedureType = " + t.get(1)
				+ " ) [ " + b(0.20) + " ] else [ " + b(0.35) + " ] ]");
	}

	/** [orig]: a procedure with a short tender period is likelier if any of its lots is rigged. */
	private void period() {
		MFrag f = d.mfrag("Period_MF");
		OrdinaryVariable l = d.ov(f, "l", "Lot"), p = d.ov(f, "p", "Procedure");
		shortTenderPeriod = d.bool(d.resident(f, "ShortTenderPeriod", p));
		d.input(f, shortTenderPeriod, collusion, in("Collusion"), l);
		d.ctxEquals(f, "Period_Procedure", p, procedureOf, l);
		shortTenderPeriod.setTableFunction("if any l have ( Collusion = true ) [ " + b(0.60) + " ] else [ " + b(0.15) + " ]");
	}

	/** [bigger] [hidden]: a tender is the pair of an organisation and a lot; cover bids and rotation. */
	private void tender() {
		MFrag f = d.mfrag("Tender_MF");
		OrdinaryVariable k = d.ov(f, "k", "Tender"), l = d.ov(f, "l", "Lot");
		turnDue = d.bool(d.resident(f, "TurnDue", k));
		turnDue.setTableFunction(bool(0.25));
		coverBid = d.bool(d.resident(f, "CoverBid", k));
		d.input(f, coverBid, collusion, in("Collusion"), l);
		d.input(f, coverBid, turnDue, in("TurnDue"), k);
		d.ctxHolds(f, "Tender_Lot", inLot, k, l);
		coverBid.setTableFunction("if any l have ( Collusion = true ) [ if any k have ( TurnDue = true ) [ " + b(0.70) + " ] else [ " + b(0.40)
				+ " ] ] else [ if any k have ( TurnDue = true ) [ " + b(0.05) + " ] else [ " + b(0.02) + " ] ]");
		priceBand = d.resident(f, "PriceBand", k);
		List<String> s = d.states(priceBand, "Low", "Near", "High");
		priceStates = s;
		d.input(f, priceBand, coverBid, in("CoverBid"), k);
		priceBand.setTableFunction("if any k have ( CoverBid = true ) [ " + s.get(0) + " = 0.05, " + s.get(1) + " = 0.75, " + s.get(2)
				+ " = 0.20 ] else [ " + s.get(0) + " = 0.30, " + s.get(1) + " = 0.40, " + s.get(2) + " = 0.30 ]");
	}

	/**
	 * [uncertain]: the fallback of the design, {@code Awarded(k)}, for each tender, in place of the entity-valued
	 * {@code WinnerOf(l)}: its local distribution cannot be written for a lot with a varying number of tenders (the
	 * states of an entity-valued node must be the instance names). "Exactly one winner" is therefore not enforced.
	 */
	private void award() {
		MFrag f = d.mfrag("Award_MF");
		OrdinaryVariable k = d.ov(f, "k", "Tender"), l = d.ov(f, "l", "Lot");
		awarded = d.bool(d.resident(f, "Awarded", k));
		d.input(f, awarded, priceBand, in("PriceBand"), k);
		d.input(f, awarded, coverBid, in("CoverBid"), k);
		d.ctxHolds(f, "Award_Lot", inLot, k, l);
		List<String> s = priceStates;
		awarded.setTableFunction("if any k have ( CoverBid = true ) [ " + b(0.10) + " ] "
				+ "else if any k have ( PriceBand = " + s.get(0) + " ) [ " + b(0.50) + " ] "
				+ "else if any k have ( PriceBand = " + s.get(1) + " ) [ " + b(0.20) + " ] else [ " + b(0.05) + " ]");
	}

	/** [time] [uncertain]: the state of a contract over periods. */
	private void contract() {
		MFrag f = d.mfrag("Contract_MF");
		OrdinaryVariable l = d.ov(f, "l", "Lot"), q = d.ov(f, "q", "Period"), qPrev = d.ov(f, "qPrev", "Period"),
				k = d.ov(f, "k", "Tender");
		contractState = d.resident(f, "ContractState", l, q);
		List<String> c = d.states(contractState, "Running", "Modified", "Closed");
		d.input(f, contractState, contractState, in("ContractState"), l, qPrev);
		d.input(f, contractState, collusion, in("Collusion"), l);
		d.input(f, contractState, awarded, in("Awarded"), k);
		d.input(f, contractState, priceBand, in("PriceBand"), k);
		d.ctxEquals(f, "Contract_Period", q, periodOf, l);
		d.ctxEquals(f, "Contract_qPrev", qPrev, previous, q);
		d.ctxHolds(f, "Contract_Lot", inLot, k, l);
		List<String> p = priceStates;
		contractState.setTableFunction("if any qPrev have ( ContractState = " + c.get(2) + " ) [ " + row(c, 0, 0, 1) + " ] "
				+ "else if any qPrev have ( ContractState = " + c.get(1) + " ) [ " + row(c, 0.10, 0.50, 0.40) + " ] "
				+ "else if any l.k have ( Collusion = true & Awarded = true & PriceBand = " + p.get(0) + " ) [ " + row(c, 0.60, 0.30, 0.10) + " ] "
				+ "else if any l have ( Collusion = true ) [ " + row(c, 0.75, 0.20, 0.05) + " ] "
				+ "else [ " + row(c, 0.85, 0.10, 0.05) + " ]");
	}

	// ------------------------------------------------------------------------------------------ helpers

	private String in(String parent) {
		return parent + "_in" + (++inputs);
	}

	private static String num(double p) {
		return String.format(Locale.ROOT, "%.4f", p);
	}

	/** {@code true = p, false = 1 - p} (the absurd state keeps none). */
	private static String b(double p) {
		return "true = " + num(p) + ", false = " + num(1 - p) + ", absurd = 0";
	}

	private static String bool(double p) {
		return "[ " + b(p) + " ]";
	}

	private static String row(List<String> states, double a, double b, double c) {
		return states.get(0) + " = " + num(a) + ", " + states.get(1) + " = " + num(b) + ", " + states.get(2) + " = " + num(c);
	}

	// ------------------------------------------------------------------------------------------ the facts of a small scene

	/** A small scene for queries: one market over three periods, one buyer, one lot, two tenders by two related firms. */
	public static void addScene(MultiEntityBayesianNetwork mebn) {
		ObjectEntityContainer c = mebn.getObjectEntityContainer();
		ObjectEntityInstance m1 = inst(mebn, "Market", "M1"), b1 = inst(mebn, "Buyer", "B1"), p1 = inst(mebn, "Procedure", "P1"),
				l1 = inst(mebn, "Lot", "L1"), k1 = inst(mebn, "Tender", "K1"), k2 = inst(mebn, "Tender", "K2"),
				o1 = inst(mebn, "Organisation", "O1"), o2 = inst(mebn, "Organisation", "O2"), h1 = inst(mebn, "Person", "H1");
		ObjectEntityInstance[] q = { inst(mebn, "Period", "Q1"), inst(mebn, "Period", "Q2"), inst(mebn, "Period", "Q3") };
		for (int i = 0; i < 3; i++) {
			finding(mebn, "Previous", new ObjectEntityInstance[] { q[i] }, q[Math.max(0, i - 1)]);
		}
		finding(mebn, "MarketOf", new ObjectEntityInstance[] { l1 }, m1);
		finding(mebn, "PeriodOf", new ObjectEntityInstance[] { l1 }, q[2]);
		finding(mebn, "ProcedureOf", new ObjectEntityInstance[] { l1 }, p1);
		finding(mebn, "BuyerOf", new ObjectEntityInstance[] { p1 }, b1);
		Entity yesRival = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		finding(mebn, "RivalPair", new ObjectEntityInstance[] { l1, o1, o2 }, yesRival);
		finding(mebn, "RivalPair", new ObjectEntityInstance[] { l1, o2, o1 }, yesRival);
		Entity yes = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		finding(mebn, "InLot", new ObjectEntityInstance[] { k1, l1 }, yes);
		finding(mebn, "InLot", new ObjectEntityInstance[] { k2, l1 }, yes);
		finding(mebn, "NamedIn", new ObjectEntityInstance[] { h1, o1 }, yes);
		finding(mebn, "NamedIn", new ObjectEntityInstance[] { h1, o2 }, yes);
		finding(mebn, "CandidatePair", new ObjectEntityInstance[] { o1, o2 }, yes);
		finding(mebn, "CandidatePair", new ObjectEntityInstance[] { o2, o1 }, yes);
	}

	private static ObjectEntityInstance inst(MultiEntityBayesianNetwork mebn, String type, String name) {
		try {
			ObjectEntityInstance i = mebn.getObjectEntityContainer().getObjectEntityByName(type).addInstance(name);
			mebn.getObjectEntityContainer().addEntityInstance(i);
			return i;
		} catch (Exception e) {
			throw new IllegalStateException(name, e);
		}
	}

	private static void finding(MultiEntityBayesianNetwork mebn, String node, ObjectEntityInstance[] args, Entity value) {
		try {
			ResidentNode n = mebn.getDomainResidentNode(node);
			n.addRandomVariableFinding(new RandomVariableFinding(n, args, value, mebn));
		} catch (Exception e) {
			throw new IllegalStateException(node, e);
		}
	}
}

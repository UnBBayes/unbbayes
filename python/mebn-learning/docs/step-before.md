# A variable that depends on the step before (#3042)

Does UnBBayes answer correctly when a variable depends on the step before? **Yes, if the first step is written in the right way.** This page says which ways are
right. It is for the design of learning over time (#2585). The learner and the export don't write such models yet.

## How it was tested

Two small MTheories were written by hand, with three steps. Every answer was compared with the sum over all worlds, computed outside UnBBayes, and had to agree
within 1e-6. The questions are about steps 1, 2 and 3: without evidence, with evidence only at an earlier step, only at a later one, and at both.
The tests are in `StepBeforeTest` (`modules/unbbayes.learning.mebn`).

| Model | Depends on |
|---|---|
| **The variable itself:** S(x, t) | S(x, t-1), as a recursive MFrag over ordered steps, and another parent, W(t) |
| **Another variable:** A(t) | B(t-1), through a relation *Before* that is given as findings, and W(t). B(t) depends on A(t) |

## The variable itself

At step 1, UnBBayes adds no parent from the step before. The other parent stays.

| How the table is written | Answers |
|---|---|
| The first step has lines of its own: *if S before = s0 … else if s1 … else if s2 … else* the first step's lines, which read W | **Right** |
| The last state is the *else*, as the export writes other tables today | **Wrong.** Step 1 gets the lines of the last state. It still reads W. There is no warning. Without evidence, step 1 is off by up to 0.145 |
| Right table, but nobody said which step comes before which | **None.** UnBBayes stops and names the steps, from MEBN 1.24.0. Before, every step counted as the first, without a warning (#3550): without evidence, step 3 was off by up to 0.08. A question that doesn't need the step before is answered |

It doesn't matter whether the table asks for S before or for W first. A saved model that is loaded again gives the same answers. The steps can also come with
the question: from MEBN 1.24.0 they have the order in which the call gives them, after the model's own.

## Another variable

From step 2 on, the parent is always the one at the previous step, and UnBBayes doesn't take it for a recursion of its own. That holds with ordered and with
unordered steps. What matters is what the data say about step 1.

| Step 1 in the data | How A reads the step before | Answers |
|---|---|---|
| No finding | directly | **None.** The step before is unknown, so it could be any step. UnBBayes stops and says that *Before(t1) is unknown*, and that A would depend on itself, for questions about steps 2 and 3 too |
| Points to itself, with the condition that the two steps differ | directly | **Wrong.** The condition fails at step 1, so UnBBayes takes the last line of the table and drops W too. In the test, step 1 is off by up to 0.5. The network's warnings mention it |
| Points to itself, with the condition that the two steps differ | through one yes/no helper variable for each state of B, as the export already writes *any* | **Right,** also after saving and loading |

With helpers, step 1 has *no* in all of them. So the table can have lines of its own for step 1. If it doesn't, step 1 gets the lines of the last state, as above.

**A warning alone isn't a sign of the error.** The right way, with helpers, also gives the warning that an MFrag instance uses the default distribution: once for
each helper of step 1. There it is expected, because a helper's default is *no*. The wrong way, without helpers, gives the same warning once, for the variable
itself.

## What an export has to do

1. Write lines for the first step, for both kinds of parent.
2. For the variable itself: set the order of the steps.
3. For another variable: give step 1 a finding that points to itself, add the condition that the two steps differ, and use helpers.

**Not tested:** more than three steps, more than one parent from the step before, and a variable that depends on itself through a relation instead of ordered steps.

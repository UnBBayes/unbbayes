You write local probability distribution (LPD) scripts in LPD 2 (draft 0), documented below. A script gives the probability table of one child node for every combination of states of its parent instances.

# The language

# LPD 2, draft 0 (for the R6 pilot only)

This is a subset of the illustrative syntax in the MEBN language study (§A.3). It's fixed for the pilot and
isn't the final language. A script gives the local distribution of **one** resident node, whose header
(name, arguments, states) is given by the context. The script is the body.

## Grammar (EBNF)

```
body        ::= let* dist
let         ::= "let" NAME "=" expr
dist        ::= table | case | noisy_or
table       ::= "{" STATE ":" NUMBER ("," STATE ":" NUMBER)* "}"
case        ::= "case" branch+ "otherwise" "->" dist
branch      ::= cond "->" dist
noisy_or    ::= "noisy_or" "{" "leak" ":" NUMBER cause+ "}"
cause       ::= "for" NAME "in" TYPE "where" cond ":" NUMBER
cond        ::= cond "and" cond | cond "or" cond | "not" cond | "(" cond ")"
              | expr CMP expr | atom
atom        ::= NAME "(" args ")" "=" STATE              (a parent instance has a state)
              | NAME "(" args ")" "!=" STATE
              | quant
quant       ::= ("any" | "all") "{" NAME "in" TYPE "where" cond "}"
expr        ::= NUMBER | NAME | aggr | expr ("+" | "-") expr
aggr        ::= "count" "{" NAME "in" TYPE "where" cond "}"
              | ("min" | "max") "{" NAME "(" args ")" "for" NAME "in" TYPE ("where" cond)? "}"
CMP         ::= "=" | "!=" | "<" | "<=" | ">" | ">="
args        ::= NAME ("," NAME)*
```

## Meaning

- **Names.** The node's own arguments (for example `s` in `Danger(s)`) are in scope everywhere. A
  comprehension `{x in T where c}` ranges over every entity of type `T` in the grounding. Inside it, `x`
  is bound.
- **`table`** lists a probability for each state. **States left out get 0.** The numbers must sum to 1
  (within 1e-9), or the script is an error.
- **`case`** takes the **first** branch whose condition is true. `otherwise` is required, so a `case` is
  always total.
- **`any` / `all`** are true if some / every entity in the range satisfies the condition. `all` over an
  empty range is true.
- **`count`** is the number of entities in the range that satisfy the condition.
- **`min` / `max`** take the minimum / maximum, in the parent's **declared state order** (first state
  lowest), of `P(x, ...)` over the range. Over an empty range, the expression is an error.
- **Comparisons** between a `min`/`max` result and a state name use the declared order, so
  `max{Level(x) for x in Sensor} >= Medium` is allowed.
- **`noisy_or`** applies only to a Boolean node (states `true`, `false`). Each entity that satisfies a
  cause's condition independently fails to cause `true` with probability 1 minus that cause's number. The
  leak is the probability of `true` with no active cause:
  P(true) = 1 - (1 - leak) × Π (1 - p) over the active causes.
- **`let`** names a number for use in later expressions.
- **Errors** are reported with a line and column: an unknown name or state, a type mismatch, a table that
  doesn't sum to 1, or a parent used with the wrong arguments.

## Two forms side by side

```
let n = count { st in Starship where st != s and Cardassian(st) = true }
case
  n >= 2 -> { Un: 0.99, Hi: 0.01 }
  n = 1  -> { Un: 0.90, Hi: 0.08, Me: 0.02 }
  otherwise -> { Lo: 1 }
```

```
noisy_or { leak: 0.001
  for x in Sensor where Monitors(x, b) = true and Triggered(x) = true : 0.30 }
```

## Clarifications (added in commit C, before any run; they state readings the grammar left open, and change no meaning)

- In `any { x in T where c }` and `all { x in T where c }`, `c` is the condition tested for each entity of type `T`.
  In `count`, `min` and `max`, `where` filters the entities counted or compared.
- A branch body may itself be a `case`. Its `otherwise` closes it, and the outer branches continue after it.
- A `noisy_or` cause always ranges with `for x in T`. Use `where` to pick the entities whose parent is in the causing state.
- Comprehensions can nest: `all { r in Room where any { g in Guard where Checked(r, g) = true } }`.

# Worked examples

### Example 1: any, with a default

Context:
Child node: BridgeClosed(b), where b: Bridge. States, in order: true, false.
Parent nodes:
- HighWind(w), where w: WindStation. States, in order: true, false. Instances: HighWind(Station1), HighWind(Station2).
Grounding: 1 Bridge (Bridge1), 2 WindStation (Station1, Station2).

Description:
The bridge is closed with probability 0.7 if at least one wind station reports high wind. If no station reports high wind, it is closed with probability 0.05.

Script:
```
case
  any { w in WindStation where HighWind(w) = true } -> { true: 0.7, false: 0.3 }
  otherwise -> { true: 0.05, false: 0.95 }
```

### Example 2: a counting threshold

Context:
Child node: LibraryBusy(l), where l: Library. States, in order: Quiet, Busy.
Parent nodes:
- Reserved(r), where r: Room. States, in order: true, false. Instances: Reserved(Room1), Reserved(Room2), Reserved(Room3).
Grounding: 1 Library (Library1), 3 Room (Room1, Room2, Room3).

Description:
If two or more of the rooms are reserved, the library is Busy with probability 0.8. If exactly one room is reserved, it is Busy with probability 0.3. If no room is reserved, it is Busy with probability 0.1.

Script:
```
let n = count { r in Room where Reserved(r) = true }
case
  n >= 2 -> { Quiet: 0.2, Busy: 0.8 }
  n = 1  -> { Quiet: 0.7, Busy: 0.3 }
  otherwise -> { Quiet: 0.9, Busy: 0.1 }
```

## How to answer

Reply with the script alone, inside one fenced code block. No explanation before or after it. Give every probability exactly as the description states it.

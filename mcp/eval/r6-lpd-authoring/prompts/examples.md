# Worked examples (written by the prompt writer, not among the 30 items)

Both languages get the same two examples: an "if any … otherwise" rule, and a counting threshold.

## Example 1: any, with a default

Context:
Child node: BridgeClosed(b), where b: Bridge. States, in order: true, false.
Parent nodes:
- HighWind(w), where w: WindStation. States, in order: true, false. Instances: HighWind(Station1), HighWind(Station2).
Grounding: 1 Bridge (Bridge1), 2 WindStation (Station1, Station2).

Description:
The bridge is closed with probability 0.7 if at least one wind station reports high wind. If no station reports high wind, it is closed with probability 0.05.

Today's script:
```
if any w have ( HighWind = true ) [
   true = 0.7,
   false = 0.3
] else [
   true = 0.05,
   false = 0.95
]
```

LPD 2 (draft 0):
```
case
  any { w in WindStation where HighWind(w) = true } -> { true: 0.7, false: 0.3 }
  otherwise -> { true: 0.05, false: 0.95 }
```

## Example 2: a counting threshold

Context:
Child node: LibraryBusy(l), where l: Library. States, in order: Quiet, Busy.
Parent nodes:
- Reserved(r), where r: Room. States, in order: true, false. Instances: Reserved(Room1), Reserved(Room2), Reserved(Room3).
Grounding: 1 Library (Library1), 3 Room (Room1, Room2, Room3).

Description:
If two or more of the rooms are reserved, the library is Busy with probability 0.8. If exactly one room is reserved, it is Busy with probability 0.3. If no room is reserved, it is Busy with probability 0.1.

Today's script (CARDINALITY counts the parent combinations that passed the if-clause; MIN and MAX turn a count into a 0-or-1 indicator):
```
if any r have ( Reserved = true ) [
   n = CARDINALITY(r),
   twoplus = MIN(1 ; MAX(0 ; n - 1)),
   Busy = 0.3 + (0.5 * twoplus),
   Quiet = 1 - Busy
] else [
   Quiet = 0.9,
   Busy = 0.1
]
```

LPD 2 (draft 0):
```
let n = count { r in Room where Reserved(r) = true }
case
  n >= 2 -> { Quiet: 0.2, Busy: 0.8 }
  n = 1  -> { Quiet: 0.7, Busy: 0.3 }
  otherwise -> { Quiet: 0.9, Busy: 0.1 }
```

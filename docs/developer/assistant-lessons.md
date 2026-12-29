# Assistant lessons

Lessons ([#914](https://github.com/UnBBayes/unbbayes/issues/914)) walk a learner through a
tutorial inside the assistant panel. The text is written by people, and code decides whether
each step is done, so a lesson goes the same on a small local model, a hosted one, or with the
model unreachable. The model only explains and answers questions; it is told which step the
user is on and that the **Check** button, not the model, moves the lesson on.

## Where they live

- `src/main/resources/unbbayes/assistant/lessons/index.json`: the lessons, in order.
- `<id>.json`: one lesson. Ids are lower case letters, digits and hyphens.
- Network files a lesson starts from (for example `asia.net`) sit in the same folder. The
  window opens one as a copy without a file, as **File > Open Example** does, so Save asks the
  learner where to put it, and starting the lesson again never touches what they saved.

Code: `unbbayes.assistant.Lesson` (the file), `unbbayes.assistant.LessonRun` (the step the
user is on, and the checks), and the lesson bar in `unbbayes.gui.assistant.AssistantPanel`.

## Format

```json
{"id": "build-it",
 "title": {"en": "Build it yourself", "pt": "Monte você mesmo"},
 "summary": {"en": "...", "pt": "..."},
 "tutorial": {"en": "https://...", "pt": "https://..."},
 "start": "empty",
 "steps": [
  {"do": {"en": "Add a node named **Rain** ...", "pt": "..."},
   "hint": {"en": "...", "pt": "..."},
   "check": {"type": "nodes", "nodes": {"Rain": ["yes", "no"]}}}
 ]}
```

`start` is `empty` (a new network), `current` (the network open, or a new one) or a file in
the lessons folder. Texts are Markdown, in English and Portuguese.

## Checks

| `type` | Passes when |
|---|---|
| `none` | always: the step asks the user to read or try; the button says **Next** |
| `nodes` | each node exists; with a list of states, it has exactly those (`null`: any states) |
| `edges` | each arrow `[from, to]` exists |
| `tables` | each node's table was filled in (it isn't a new node's default table) |
| `compiled` | the window is compiled |
| `evidence` | the window shows at least these findings, `{"X": "yes"}` |
| `all` | every check in `checks` passes |

Names and states ignore case. Checks read `describe_network` and
`Workspace.windowState()` (the editor answers from its window).

## Tests

`LessonTest` loads every lesson, checks both languages are there, and replays each one: it
makes the edits a learner would make, with the action layer, and asserts each checkpoint fails
before them and passes after. A new lesson needs a replay there.
`AssistantPanelTest.aLessonRunsFromTheLessonBar` and
`AssistantWindowTest.aLessonOpensItsNetworkInTheMainWindow` cover the panel and the window.

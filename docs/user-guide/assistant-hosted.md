# Use a hosted model with the assistant

!!! warning "Preview"
    The [UnBBayes Assistant](assistant.md) is in development builds and in alpha and beta releases for now.

The assistant needs a language model. If this computer can't run one, a hosted service can:
Google Gemini, OpenAI, Anthropic or another compatible one, each with your own key. This page shows how to set up Gemini, what leaves your
computer, and which limits you may meet.

UnBBayes never chooses a cloud service for you. If Ollama isn't running on this computer, no service is selected
until you pick one.

!!! danger "Two things to know before you use Gemini"
    **In the European Economic Area, Switzerland or the United Kingdom, you need a paid key.** Google's
    [terms](https://aistudio.google.com/docs/terms) allow only the paid service in apps offered to people there.

    **On the free tier, don't use a network with private data.** Google uses what you send, and the answers, to improve its products, and
    human reviewers may read them. Google's terms say not to submit "sensitive, confidential, or personal
    information" to it. With a model that
    [Ollama](assistant.md#set-it-up) runs on your own computer, your network and questions stay there.

    The setup screen shows both notes when you choose Gemini.

What this page says about Google comes from Google's own pages, read on 2026-12-23. Services change their terms,
prices and limits, so check the linked pages.

## Before you start

[Google's terms](https://aistudio.google.com/docs/terms) for the Gemini API, in short:

- You must be 18 or older.
- The API is meant for professional or business use, not consumer use.
- You may not use it in clinical practice or to provide medical advice. UnBBayes comes with medical example networks;
  they are for learning.
- It is only for people in an [available region](https://aistudio.google.com/docs/available-regions).
- In the European Economic Area, Switzerland and the United Kingdom, you need a paid key: one from a Google Cloud
  project with active billing.

## Set up Gemini

1. In the assistant's setup screen, choose **Google Gemini** as the service. If you already use another service,
   click **Settings** first. Read the two notes that appear.
2. Click **Get a key**. Google AI Studio opens in your browser. Sign in and accept the terms; a new user gets a
   project and a key automatically. Otherwise, create a key on the **API Keys** page. For the paid service, the key's
   project needs [billing](https://aistudio.google.com/docs/billing).
3. Copy the key into **API key**, and leave the model as it is: `gemini-3.5-flash-lite`.
4. Click **Save and start**.

If the first message says the key was refused, wait a minute and send it again: Google says a new key can take up to
one minute to work.

For **OpenAI** or **Anthropic**, the steps are the same with a paid key. **Other OpenAI-compatible service** also
asks for its address.

## Keep your key safe

- UnBBayes saves the key only on this computer, in `~/.unbbayes/assistant.properties`, as plain text. On macOS and
  Linux, only your user account can read the file. On Windows, it's in your user folder.
- The key is sent only to the service's address shown in the setup screen.
- Don't share that file or put it in a repository. The conversations you
  [save](assistant.md#save-and-share-a-conversation) don't contain the key.
- If the key leaks, make a new one, save it in **Settings**, then delete the old one.

## What is sent

UnBBayes sends nothing until you send a message. Then the service gets one or more requests, each with:

| What | When |
|---|---|
| Your messages in this conversation, and the assistant's answers | in every request |
| The assistant's instructions, your interface language and the list of its tools | in every request |
| The lesson and the step you are on | while a lesson runs |
| Your network's name, nodes, states, arcs, descriptions, positions, notes on where numbers came from, and evidence | when the model reads your network, which it does for most questions about it |
| Tables and calculated probabilities | when the model asks for them |
| Changes the assistant made, and whether you undid them | once made |
| Sections of this site's help pages | when they match your question, or the model searches the help |
| The model's name and your **Model thinking** choice | in every request (thinking only if you set it) |

- **It adds up.** Once something is in the conversation, it's sent again with every later request. **New chat** starts
  an empty conversation, and so does sending a message from another network's window.
- **Not sent:** your network's file name and folder, other open networks, or other files. Text you typed into the
  network, such as a description, is part of it and is sent.
- **Your internet address:** as with any website, the service sees the address you connect from.
- **The help search runs on your computer.** UnBBayes downloads this site's search index from `unbbayes.org`; your
  question and key don't go there.

`HostedProviderRequestTest` checks the main points above in the code: nothing goes out before the first message, the
key goes only to the service, the network goes when the model reads it, and file paths don't go at all.

## What Google does with it

| | Free tier* | Paid (a project with billing) |
|---|---|---|
| Used to improve Google's products | yes | no |
| Human reviewers may read it | yes; Google first separates it from your account, key and project | not to improve products |
| Kept to detect misuse | 55 days | for a limited time |

\* In the European Economic Area, Switzerland and the United Kingdom, Google's terms apply the paid tier's data rules to
free use too: see [Before you start](#before-you-start).

Sources: Google's [terms](https://aistudio.google.com/docs/terms),
[pricing](https://aistudio.google.com/docs/pricing#gemini-3.5-flash-lite) and
[usage policies](https://aistudio.google.com/docs/usage-policies). The usage
policies give the 55 days without saying whether the paid tier differs. In either case, authorized Google staff may
look at a project flagged for misuse. For another service, read its own terms.

## Limits

Google limits the requests per minute, the input tokens (pieces of text) per minute, and the requests per day.

- **Your numbers are in AI Studio.** Google's [rate-limits page](https://aistudio.google.com/docs/rate-limits) gives
  no free-tier numbers for `gemini-3.5-flash-lite`; see [your own limits](https://aistudio.google.com/rate-limit).
- **They count per project**, not per key, so a second key in the same project doesn't add any.
- **The daily count starts again at midnight Pacific time.**
- **One message can take several requests:** one each time the model uses its tools, up to about 40. Building a
  network takes more than a single question.

When something goes wrong, the assistant says the model couldn't answer and gives the reason:

| The message says | What to do |
|---|---|
| "too many requests (a rate or free-tier limit)" | Wait a minute, then send it again. |
| "the daily request limit is used up" | Wait until after midnight Pacific time, or use Ollama. |
| "the service is busy" | Google's side is overloaded. Try again in a minute. |
| "error 400 (Please pass a valid API key)" | The key is wrong, perhaps copied only in part. Paste it again in **Settings**. |
| "the key was refused" | A new key can take a minute to work. If it still fails, check the key in **Settings**. |
| "the model or address was not found" | Check the model's name in **Settings**. |

## How well it does

We ran our 98 tasks five times with `gemini-3.5-flash-lite` on the free tier, from 22 to 26 December 2026. It passed 378 of
the 444 tasks that could be graded (85%), usually in about 5 seconds. Another 46 were lost, nearly all to the daily limit.

- **Questions about a network:** all 50 about probabilities passed, and 33 of 36 about which nodes affect each other.
- **Building a network: ask for the whole network at once.** That passed 8 of 10 times. Building it together, step by step,
  passed 0 of 42 times: most often it filled in the tables before asking for your numbers.
- **Check every table it fills in, also with your own numbers.** In three of our tasks it wrote the numbers the wrong way round
  7 times out of 14, and its answer still gave them the right way round ([#4387](https://github.com/UnBBayes/unbbayes/issues/4387)).

The tools make the difference: on 22 questions graded both ways, it got 21 right with the UnBBayes tools and 14 without them.
We haven't measured the newest version of the assistant with Gemini yet.
[Assistant evaluation](../developer/assistant-evaluation.md) has the details.

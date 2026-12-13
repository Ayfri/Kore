---
root: .components.layouts.MarkdownLayout
title: Writing Minecraft Datapacks with Claude Code and Codex
nav-title: AI Agents
description: Set up Claude Code, Codex or another coding agent to write Kore datapacks with the current API, by installing the Kore skill and letting the agent build and check the pack itself.
keywords: kore claude code, kore codex, ai datapack generator, minecraft datapack ai, claude code minecraft, codex minecraft datapack, agent skill kotlin, llms.txt
date-created: 2026-12-13
date-modified: 2026-12-13
routeOverride: /docs/guides/ai-agents
---

# AI agents

Claude Code, Codex and other coding agents can write a Kore pack for you, but each Kore release changes part of the
API, and a model often remembers an older one. Two steps keep the agent on the current API: give it the Kore skill, and
let it build the pack to check its own work.

## Install the Kore skill

The [Kore skill](https://github.com/Kore-Minecraft/Kore-Skill) is an [Agent Skill](https://agentskills.io): a folder of
instructions your agent loads on its own when you work on a Kore pack. Install it from your project:

```bash
npx skills add Kore-Minecraft/Kore-Skill
```

The command asks which agents to install it for. With Claude Code alone, copying the repository into
`~/.claude/skills/kore-user-guide/` works too.

The skill gives the agent the project setup, which module a feature needs, the runnable examples of the
[playground](/playground) for the latest release, and a table of the APIs each release renamed, so it can fix code
written for an older one.

## Let the agent build the pack

Ask the agent to run `./gradlew koreBuild` and fix what it reports until the build is clean. A compile error points at a
wrong name or a missing import, and a [validation](/docs/guides/validation) warning at a command or a reference the game
would skip:

```
Make the stick give 1 point in a "clicks" sidebar on right click, and a diamond at 10 points.
Run ./gradlew koreBuild and fix every error and validation warning before you stop.
```

## Docs for agents

Every doc page has a plain Markdown copy at its URL with `.md` appended, such as
[`/docs/getting-started.md`](https://kore.ayfri.com/docs/getting-started.md), and the "Copy page as Markdown" button
copies it for a chat. [llms.txt](https://kore.ayfri.com/llms.txt) lists every page and
[llms-full.txt](https://kore.ayfri.com/llms-full.txt) holds all of them in one file.

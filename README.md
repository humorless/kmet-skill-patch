# kmet-skill-patch

Change what someone else's skill says in [kmet](https://github.com/kmetia/kmet-agent), without forking it. You write a small Markdown patch, and the agent reads the skill with your patch applied. The installed skill is never edited, so you can upgrade it without merging anything.

It works however the skill is loaded: when the model reads it, or when you type `/skill:name`.

```mermaid
flowchart LR
    S["Installed skill<br/>(never edited)"] --> C{{"Before each run"}}
    P["Your patch<br/>skill-patches/…/name.md"] --> C
    C --> K["Patched copy<br/>skill-patch-copies/"]
    K --> A["Agent reads<br/>the patched text"]
    U["Skill upgrade"] -.->|replaces| S
```

This is the kmet version of [skill-patch](https://github.com/humorless/skill-patch) for Claude Code, which explains [why you would patch a skill](https://github.com/humorless/skill-patch#rationale) rather than fork it. Patch files have the same format in both, but [some things differ](#differences-from-the-claude-code-version). This one is young: expect rough edges.

## Example

[Superpowers](https://github.com/obra/superpowers) tells the agent to carry out a plan without asking you, and names four things it must stop for. To add a fifth, save this as `~/.kmet/agent/skill-patches/superpowers/executing-plans.md`:

```markdown
<replace>
Four things stop you, and only these:
</replace>
<with>
Five things stop you, and only these: a business decision nobody made;
</with>

<replace>
Only the four stops stop you.
</replace>
<with>
Only the five stops stop you.
</with>
```

The next time the agent loads `executing-plans`, it reads your version. The [`policy-mechanism`](#ready-made-set-policy-mechanism) set has the full version of this patch.

## Install

Needs kmet v0.6.4 or newer, on Babashka. v0.6.4 is the version it was tested with. The first line of kmet's screen names the runtime: `kmet (babashka)`.

1. Install the package:

   ```sh
   kmet install git:github.com/humorless/kmet-skill-patch//src
   ```

2. Turn it on, as kmet does not load an extension just because it is installed. Select `skill-patch` in `kmet plugins`, or add its row to `~/.kmet/agent/patch.edn`:

   ```clojure
   {:rows [{:id :ext/skill-patch :plugin :ext/skill-patch}]}
   ```

   If the file already has `:rows`, add the inner map to them.

3. Start kmet again and type `/skill-patch`. Without any patches yet, it answers `No patch applies` and lists the directories it looked in.

To remove it, take the row out again and run `kmet remove git:github.com/humorless/kmet-skill-patch//src`. Your patches stay where they are.

## Write a patch

The path of the file names the skill:

| Skill | Patch file |
| --- | --- |
| `brainstorming` from the package `superpowers` | `skill-patches/superpowers/brainstorming.md` |
| `tea-guide`, wherever it comes from | `skill-patches/tea-guide.md` |

The package is the name of the directory that holds the skill's `skills/` directory. For a package from GitHub, that is the name of the repository.

Put `skill-patches/` in one of these places, or both:

| Place | Applies to |
| --- | --- |
| `~/.kmet/agent/skill-patches/` | every project |
| `<project>/.kmet/skill-patches/` | that project |

`<project>` is the directory you started kmet in, not the root of the repository around it. When several files name the same skill, all of them apply: yours first, then the project's.

### Add text

Whatever you write is added to the end of the skill:

```markdown
Also state that the cup should be prewarmed.
```

### Replace or remove a passage

```markdown
<replace>
steep 3 minutes
</replace>
<with>
steep 7 minutes
</with>
```

- Each tag stands alone on its line, not indented, and `<with>` comes right after `</replace>`.
- The passage must occur exactly once in the skill's text below its frontmatter, character for character. It may span lines.
- Leave `<with>` empty to remove the passage.
- A file can hold several blocks, applied in order, and text to add around them.

An edited patch applies from your next message. The agent does not read a skill again by itself, so ask it to if it has already read the old text.

## See whether it worked

`/skill-patch` lists the patches of every skill kmet has loaded:

```text
brainstorming: applied
  /home/you/.kmet/agent/skill-patches/superpowers/brainstorming.md
tea-guide: incomplete, found 0 times, block skipped: "steep 3 minutes"
  /home/you/.kmet/agent/skill-patches/tea-guide.md
```

| Status | Meaning |
| --- | --- |
| `applied` | the whole patch is in the skill |
| `incomplete` | a passage was not found exactly once; that block is skipped and the rest applies |
| `invalid` | the file has a mistake, such as a tag that is not closed; none of it applies |

A patch that is not in the list has the wrong path, or its skill is not installed.

**Run `/skill-patch` after you upgrade a skill.** An upgrade can reword a passage you replace, and nothing else tells you that the block is now skipped.

## Ready-made set: `policy-mechanism`

[`examples/policy-mechanism/`](examples/policy-mechanism/) makes [Superpowers](https://github.com/obra/superpowers) keep policy (business decisions that someone will want to change) apart from mechanism (the stable code that carries them out). The distinction comes from Arne Brasseur's article [Improve your code by separating mechanism from policy](https://lambdaisland.com/blog/2022-03-10-mechanism-vs-policy).

| When | File | What it does |
| --- | --- | --- |
| Design | `brainstorming.md` | adds: find out which decisions will change, who would change them and why |
| Plan | `writing-plans.md` | adds: pass policy in, and test the mechanism with values that differ from production |
| Code | `test-driven-development.md` | replaces the verdict on an example that calls such a parameter over-engineered |
| Execution | `executing-plans.md` | replaces the rule for when to stop: a business decision nobody made is a question for you, not a guess |
| Review | the same file | adds: the reviewer checks each decision, and whoever fixes a finding loads `separating-policy` |
| Any time | the `separating-policy` skill | how to split policy from mechanism in code that already mixes them, such as a shared function with a flag for one caller |

The set also has `subagent-driven-development.md`, the counterpart of `executing-plans.md` for work done by subagents. kmet v0.6.4 has no subagents, so it does nothing useful there yet.

The set is not active until you add it. It needs Superpowers (`kmet install git:github.com/obra/superpowers`). Then copy the set from kmet's checkout of this repository:

```sh
cd ~/.kmet/agent/git/github.com/humorless/kmet-skill-patch/examples/policy-mechanism
mkdir -p ~/.kmet/agent/skill-patches ~/.kmet/agent/skills
cp -Rn skill-patches/. ~/.kmet/agent/skill-patches/
cp -Rn skills/. ~/.kmet/agent/skills/
```

The copies are yours to change, and `-n` keeps any file you already have. To stop using the set, delete them.

The patches apply to Superpowers 7.1.0 and are the same files as in skill-patch.

In a [small trial](trials/policy/README.md) with kmet v0.6.4 and DeepSeek V4.1 Flash, an agent whose plan did not say how often to retry asked for the limit in 5 of 5 answers with the set, and made one up in 5 of 5 without it.

## How it works

kmet has no event for a skill load. So before each run, the extension writes a patched copy of each skill that has a patch to `~/.kmet/agent/skill-patch-copies/`, and points kmet at the copy. The copy names the skill's original directory, so that references to its other files still work. Copies that go unused for a week are deleted.

The reasons are in [`docs/decisions.md`](docs/decisions.md).

## Limits

- **A project's patches change what your skills say.** Before you start kmet in a repository you cloned, read its `.kmet/skill-patches/`, as you would its `AGENTS.md`. kmet does not ask whether you trust a project. A patch is text only and never runs anything itself.
- Only the skill's own `SKILL.md` is patched, not other files it ships, such as prompt templates or scripts.
- A patch cannot change when a skill triggers (its `description`). It matches only the text below the frontmatter, so a passage that occurs only in the `description` is reported as `found 0 times`.
- With `--print`, kmet v0.6.4 loads no skills, so no patch applies ([kmet-agent#31](https://github.com/kmetia/kmet-agent/issues/31)).
- Jolt is untested and not supported.
- It uses kmet's internal registry, which may change in any release before 1.0.

## Differences from the Claude Code version

| | Claude Code | kmet |
| --- | --- | --- |
| Patches live in | `~/.claude/`, `<project>/.claude/` | `~/.kmet/agent/`, `<project>/.kmet/` |
| A skipped block | shows a message when the skill loads | shows only in `/skill-patch` |
| `/skill-patch` lists | your patch files, also of skills not loaded yet | patches whose skill kmet knows |
| `/skill-patch add <set>` | copies a ready-made set | not available; copy it yourself |

If you use both, one directory can serve both: link `~/.kmet/agent/skill-patches/superpowers` to `~/.claude/skill-patches/superpowers`.

## Development

```sh
bb test                 # unit tests
bb e2e [kmet command]   # a real kmet in tmux, with its own settings and a fake model
bb lint                 # needs clj-kondo and cljfmt
```

To run kmet with your working copy, link `src/` as `~/.kmet/agent/extensions/skill-patch` instead of installing the package.

## License

MIT

# kmet-skill-patch

Change what someone else's skill says in [kmet](https://github.com/kmetia/kmet-agent), without forking it. You write a small patch file; the skill itself is never edited, so it still updates as usual.

This is the kmet version of [skill-patch](https://github.com/humorless/skill-patch) for Claude Code. Patch files have the same format in both. It is young: expect rough edges.

```mermaid
flowchart LR
    S["Installed skill<br/>(never edited)"] --> C{{"Before each run"}}
    P["Your patch<br/>skill-patches/…/name.md"] --> C
    C --> K["Patched copy<br/>skill-patch-copies/"]
    K --> A["Agent reads<br/>the patched text"]
    U["Skill upgrade"] -.->|replaces| S
```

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

Needs kmet v0.6.4 or newer, on Babashka. v0.6.4 is the version it was tested with.

```sh
kmet install git:github.com/humorless/kmet-skill-patch//src
```

kmet loads an extension only when a row names it. Turn on `skill-patch` in `kmet plugins`, or add the row yourself:

```clojure
;; ~/.kmet/agent/patch.edn
{:rows [{:id :ext/skill-patch :plugin :ext/skill-patch}]}
```

## Write a patch

The path of the file names the skill:

| Skill | Patch file |
| --- | --- |
| `brainstorming` from the package `superpowers` | `skill-patches/superpowers/brainstorming.md` |
| `tea-guide` from anywhere | `skill-patches/tea-guide.md` |

The package is the directory that holds the skill's `skills/`. Put `skill-patches/` in `~/.kmet/agent/` for every project, in `<project>/.kmet/` for one, or in both.

Text in the file is added to the end of the skill. To change a passage, quote it:

```markdown
<replace>
steep 3 minutes
</replace>
<with>
steep 7 minutes
</with>

Also state that the cup should be prewarmed.
```

- Each tag stands alone on its line, and `<with>` comes right after `</replace>`.
- The passage must occur exactly once in the skill, character for character. Otherwise that block is skipped and the rest still applies.
- Leave `<with>` empty to remove the passage.

An edited patch applies from your next message. `/skill-patch` lists your patches and whether each applied.

## Ready-made set: `policy-mechanism`

[`examples/policy-mechanism/`](examples/policy-mechanism/) makes Superpowers keep policy (business decisions that someone will want to change) apart from mechanism (the stable code that carries them out). The distinction comes from Arne Brasseur's article [Improve your code by separating mechanism from policy](https://lambdaisland.com/blog/2022-03-10-mechanism-vs-policy).

| When | File | What it does |
| --- | --- | --- |
| Design | `brainstorming.md` | adds: find out which decisions will change, who would change them and why |
| Plan | `writing-plans.md` | adds: pass policy in, and test the mechanism with values that differ from production |
| Code | `test-driven-development.md` | replaces the verdict on an example that calls such a parameter over-engineered |
| Execution | `executing-plans.md` | replaces the rule for when to stop: a business decision nobody made is a question for you, not a guess |
| Review | the same file | adds: the reviewer checks each decision, and whoever fixes a finding loads `separating-policy` |
| Any time | the `separating-policy` skill | how to split policy from mechanism in code that already mixes them, such as a shared function with a flag for one caller |

`subagent-driven-development.md` does the same as `executing-plans.md` for work done by subagents. kmet has none yet, so it is of no use there for now.

The set is not active until you add it. With Superpowers and this extension installed, link it from kmet's checkout:

```sh
set=~/.kmet/agent/git/github.com/humorless/kmet-skill-patch/examples/policy-mechanism
mkdir -p ~/.kmet/agent/skill-patches ~/.kmet/agent/skills
ln -s "$set/skill-patches/superpowers" ~/.kmet/agent/skill-patches/superpowers
ln -s "$set/skills/separating-policy" ~/.kmet/agent/skills/separating-policy
```

To change the patches, copy them instead of linking: `kmet update` resets the checkout. To stop using the set, delete the two links.

The patches apply to Superpowers 7.1.0. They are the same files as in skill-patch, where a [small check](https://github.com/humorless/skill-patch/blob/main/trials/policy/RESULTS.md) in Claude Code showed their effect. That check has not been repeated in kmet.

## How it works

kmet has no event for a skill load. So before each run, the extension writes a patched copy to `~/.kmet/agent/skill-patch-copies/` and points kmet's skill registry at it. Copies that go unused for a week are deleted. The reasons are in [`docs/decisions.md`](docs/decisions.md).

## Limits

- No effect with `--print`, where kmet loads no skills ([kmet-agent#31](https://github.com/kmetia/kmet-agent/issues/31)).
- Jolt is untested and not supported.
- It uses kmet's internal registry, so a kmet release before 1.0 may break it.

## Development

```sh
bb test
bb e2e [kmet command]   # needs tmux; uses its own settings and a fake model
bb lint
```

## License

MIT

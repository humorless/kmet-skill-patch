# kmet-skill-patch

Change what someone else's skill says in [kmet](https://github.com/kmetia/kmet-agent), without forking it. You write a small patch file; the skill itself is never edited, so it still updates as usual.

This is the kmet version of [skill-patch](https://github.com/humorless/skill-patch) for Claude Code. Patch files have the same format in both. It is young: expect rough edges.

## Install

Needs kmet v0.6.3 or newer, on Babashka.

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

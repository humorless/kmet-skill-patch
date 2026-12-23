# kmet-skill-patch

A prototype of [skill-patch](https://github.com/humorless/skill-patch) for [kmet](https://github.com/kmetia/kmet-agent): change what someone else's skill says, without forking it. Patch files have the same format in both.

## Try it

Link `src/` into kmet's extensions and add its row:

```sh
mkdir -p ~/.kmet/agent/extensions
ln -s "$PWD/src" ~/.kmet/agent/extensions/skill-patch
```

```clojure
;; ~/.kmet/agent/patch.edn
{:rows [{:id :ext/skill-patch :plugin :ext/skill-patch}]}
```

Put patches in `~/.kmet/agent/skill-patches/` or `<project>/.kmet/skill-patches/`, as `<package>/<skill>.md` or `<skill>.md`. The package is the directory that holds the skill's `skills/`, such as `superpowers`. `/skill-patch` lists what applied.

## Limits

- Needs kmet v0.6.3 or newer for `:eval-only`: before that, kmet does not tell the model about skills in this mode.
- kmet loads no skills with `--print` ([kmet-agent#31](https://github.com/kmetia/kmet-agent/issues/31)), so there is nothing to patch.
- It uses kmet's internal registry, which may change before kmet 1.0.
- Tested on Babashka only.

## Development

```sh
bb test
bb e2e /path/to/kmet-agent/kmet.sh   # needs tmux; uses its own settings and a fake model
bb lint
```

Decisions are in [`docs/decisions.md`](docs/decisions.md).

## License

MIT

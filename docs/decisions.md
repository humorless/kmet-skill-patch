# Decisions

## 2026-12-24 — A separate extension that shares only the patch format

Before: skill-patch is a Claude Code plugin in TypeScript.
Decision: A kmet extension in Clojure, in its own repository. `patch.clj` is a port of `patch.ts`; patch files are the same for both.
Reason: A kmet extension is a Clojure namespace with a `srce` plugin. Nothing but the format can be shared.

## 2026-12-24 — Replace the skill in the registry, before each use

Before: skill-patch rewrites the text on Claude Code's `skill.prompt` event.
Decision: Register a patched copy under the skill's name, in `on-input` and `on-before-agent-start`, and correct the `<location>` in the run's system prompt.
Reason: kmet has no skill load event. By its source, replacing once when the extension loads cannot survive `/reload`, which loads extensions first and then empties the registry. Doing it before each use also makes an edited patch apply on the next message. `bb e2e` covers both.

## 2026-12-24 — The copy is a file

Before: The first version served the copy from memory, under a location that was no file, as kmet does for skills that extensions ship.
Decision: Write the copy to `<agent dir>/skill-patch-copies/` and point the location there.
Reason: kmet's `eval` does not pass its thread the resolver for such skills, so with `:eval-only` the model got "File not found" (`bb e2e`, kmet 94943ffb), which is reported as [kmet-agent#32](https://github.com/kmetia/kmet-agent/issues/32). A file works with every reader, `cat` included.

## 2026-12-24 — Delete copies a week after their last use

Before: Copies stayed forever, one set per project.
Decision: Each sync marks its copies as used, by their modification time. Loading the extension deletes those unused for 7 days.
Reason: Deleting them on exit could take a file from another kmet that runs in the same project.

## 2026-12-24 — No Jolt support for now

Before: The manifest declared `:loader [:sci :jolt]`, but only Babashka was ever tested.
Decision: Declare `[:sci]` and say in the README that Jolt is not supported.
Reason: A manifest should not claim what no test shows. Jolt can still load the extension through its SCI fallback, so the README has to say it.

## 2026-12-24 — Ship the policy-mechanism set, unchanged

Before: The repository had no examples; skill-patch has two sets, `basics` and `policy-mechanism`.
Decision: Copy `policy-mechanism` byte for byte, the `subagent-driven-development` patch included. Leave `basics` out.
Reason: Identical files are easy to compare and keep in step with skill-patch. `basics` patches `/code-review` and `/init`, which are Claude Code's own skills.

## 2026-12-24 — Do not patch a skill whose name is a path

Before: The copy's path was built from the skill's name and package as they came.
Decision: Skip a skill when either contains `/`, `\` or `:`, or is `.` or `..`. The skill itself still loads.
Reason: The name comes from the skill's author, and kmet only warns about a bad one. A skill named `../../../../evil` made the extension try to write outside its own directory.

## 2026-12-24 — A skipped block shows only in `/skill-patch`

Before: skill-patch shows a message when a skill loads and a block of its patch is skipped.
Decision: Show it only in `/skill-patch`, and tell the reader to run that after an upgrade.
Reason: Patches are applied before every run, whether or not the skill is used, so a message each time would be noise. Showing it once per change is possible later.

## 2026-12-25 — Patches see only the text below the frontmatter

Before: A patch was applied to the whole `SKILL.md`. A passage found only in `description` was reported as `applied`, though the skill's trigger did not change. One found in both the `description` and the body counted as 2, so its block was skipped.
Decision: `document.clj` splits the frontmatter off where kmet does, applies the patches to the body, and puts the frontmatter back unchanged. The note naming the original directory goes between the two.
Reason: Claude Code's version sees no frontmatter, and the same patch file should give the same result in both. The split is our own because kmet's `parse-frontmatter` trims the body, so its length does not tell where the body starts. Relying on that left the note out whenever the patched text ended in a newline. The namespace does not need kmet, so `bb test` covers it.

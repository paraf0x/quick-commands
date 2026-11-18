# Quick Commands Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Client-only Fabric 26.3 mod: labeled command buttons left of the survival inventory, a `/shortcuts` settings screen, and usage-based suggestions.

**Architecture:** Pure Java core (filter, placeholders, suggestions, store) with JUnit tests and no Minecraft imports. A thin client layer hooks `ScreenEvents.AFTER_INIT` for `InventoryScreen`, `ClientSendMessageEvents.COMMAND` for counting, and `ClientCommandRegistrationCallback` for `/shortcuts`. Client gametests produce the screenshots Maksym approves before release.

**Tech Stack:** Java 25, Fabric loader 0.19.5, Loom 1.18-SNAPSHOT, fabric-api 0.160.7+26.3, Gson (bundled with MC), JUnit 5.11.4, fabric-client-gametest-api-v1.

**Spec:** `docs/superpowers/specs/2026-11-18-quick-commands-design.md`

## Global Constraints

- Mod ID `quick-commands`, package `dev.paraf0x.quickcommands`, name "Quick Commands", `"environment": "client"`, depends `minecraft ~26.3`, `fabricloader >=0.19.5`, `java >=25`, `fabric-api *`.
- Gradle setup, `scripts/build.sh`, `scripts/gametest.sh` copied from `~/sign-helper` and renamed (env var `QUICKCOMMANDS_ONLINE=1` drops `--offline`; system properties prefix `quickcommands.gametest.`). Builds run only through `scripts/build.sh` (docker, `flock /tmp/claude-1000/heavy.lock`, `-m 3g`). Gradle cache `/tmp/claude-1000/gh`.
- Storage `config/quick-commands.json`, format version 1, atomic write (temp file + move), broken file renamed to `quick-commands.json.broken-<millis>`, bad rows skipped.
- Counts: at most 500 distinct keys; overflow drops the least used key (ties: the one inserted first).
- Placeholder token regex: `\{[A-Za-z0-9_]+\}`. Anything else in braces is literal text.
- Suggestion placeholder threshold: 3 distinct values at a position. Top 15 groups shown.
- Auth roots never counted: `login`, `l`, `register`, `reg`, `changepassword`, `changepw`, `2fa`, also with any `namespace:` prefix.
- Message roots: `msg`, `tell`, `w`, `whisper`, `m`, `t`, `pm` keep root + first argument then ` {text}`; `r`, `reply` keep root then ` {text}`; `mail send <name> ...` keeps `mail send <name> {text}`. Namespaced forms (`essentials:msg`) handled the same, key keeps the namespace as typed. A message command with nothing after the kept part is stored as typed.
- UI follows `~/.claude/ux-principles.md` (Fitts, Hick, Miller, Jakob, feedback, one accent color); calm look like Sign Helper 0.2.0 (`~/sign-helper/src/main/java/dev/paraf0x/signhelper/ui/Theme.java` palette may be copied).
- Agents never `git commit` or push. The controller stages after review.
- UI text and docs in English, no-ai-slop style.

## Review Focus

1. Commands with leading/trailing/double spaces and upper case (`/Warp  shop `): one key `Warp shop`, case kept, sends exactly what the button holds.
2. Chat line `/shortcuts` must open the screen even though the chat screen closes in the same tick (defer `setScreen` to next client tick) and must not count.
3. Recipe book toggled while inventory is open: column follows (re-layout on toggle, not only on init).
4. Corrupt or hand-edited JSON (missing fields, wrong types, count negative): mod starts, keeps good rows.
5. Placeholder dialog with a value containing `{x}` or spaces: substituted literally once, not re-expanded.

---

### Task 1: Scaffold

**Files:**
- Create: `settings.gradle`, `build.gradle`, `gradle.properties` (mod_version=0.1.0, maven_group=dev.paraf0x.quickcommands, archives_base_name=quick-commands), gradle wrapper (copy from `~/sign-helper`), `.gitignore` (same as sign-helper minus `libs-dev/`), `scripts/build.sh`, `scripts/gametest.sh <scenario>` (no bsw argument), `src/main/resources/fabric.mod.json`, `src/main/resources/quick-commands.mixins.json`, `src/main/java/dev/paraf0x/quickcommands/QuickCommandsClient.java` (empty `onInitializeClient`), `src/gametest/java/dev/paraf0x/quickcommands/gametest/GameTestEntry.java` (opens a singleplayer world, takes no screenshot yet, exits clean).
- `git init` in `~/quick-commands`, branch `main`.

- [ ] Step 1: copy and rename; gametest mod id `quick_commands_gametest`.
- [ ] Step 2: Run `scripts/build.sh` — expect `BUILD SUCCESSFUL`, jar `build/libs/quick-commands-0.1.0.jar`.
- [ ] Step 3: Run `scripts/gametest.sh smoke` — expect exit 0.

### Task 2: CommandFilter

**Files:** Create `src/main/java/dev/paraf0x/quickcommands/core/CommandFilter.java`, test `src/test/java/dev/paraf0x/quickcommands/core/CommandFilterTest.java`.

**Interfaces — Produces:** `static Optional<String> CommandFilter.key(String sent)` — input is the command as sent (with or without leading `/`); returns the normalized, privacy-filtered key without `/`, or empty when it must not be counted. `static String CommandFilter.normalize(String s)` — strip leading `/`, trim, collapse whitespace runs to one space.

- [ ] Step 1: tests:
  - `key("/Warp  shop ")` == `Optional.of("Warp shop")`
  - `key("home")` == `"home"`; `key("/")` and `key("   ")` empty
  - `key("/login secret")`, `key("/L x")`, `key("/authme:login x")`, `key("/2fa 123")` empty (root match case-insensitive)
  - `key("/msg Steve hey where are you")` == `"msg Steve {text}"`; `key("/essentials:msg Bob hi")` == `"essentials:msg Bob {text}"`
  - `key("/r on my way")` == `"r {text}"`; `key("/mail send Steve hello there")` == `"mail send Steve {text}"`; `key("/mail read")` == `"mail read"`
  - `key("/msg Steve")` == `"msg Steve"`
- [ ] Step 2: run `scripts/build.sh test` — fails; implement; passes.

### Task 3: Placeholders and labels

**Files:** Create `core/Placeholders.java`, test `core/PlaceholdersTest.java`.

**Interfaces — Produces:**
- `static List<String> names(String command)` — distinct placeholder names in order of first appearance.
- `static String fill(String command, Map<String,String> values)` — single pass, replaced values are not re-scanned; missing name throws `IllegalArgumentException`.
- `static String canonical(String command)` — renames placeholders to `{1}`, `{2}` by order of first appearance (`/tpa {name} {name}` → `tpa {1} {1}`), after `CommandFilter.normalize`.
- `static String proposeLabel(String command)` — normalize, drop placeholder tokens, collapse spaces, upper-case first letter: `warp shop` → `Warp shop`, `tpa {1}` → `Tpa`, `msg Steve {text}` → `Msg Steve`.

- [ ] Step 1: tests for each, plus `fill("say {a}", {a:"{b} x"})` == `"say {b} x"`, `names("a {x y} {ok}")` == `[ok]`.
- [ ] Step 2: run, fail, implement, pass.

### Task 4: Model and Store

**Files:** Create `core/Shortcut.java` (`record Shortcut(String label, String command)`), `core/Usage.java`, `core/Config.java` (`record Config(List<Shortcut> shortcuts, Usage usage)`), `core/Store.java`; tests `core/UsageTest.java`, `core/StoreTest.java`.

**Interfaces — Produces:**
- `Usage`: `void record(String key)`, `Map<String,Integer> counts()` (unmodifiable, insertion order), cap 500 per Global Constraints.
- `Store.load(Path) -> Config`, `Store.write(Path, Config)`. JSON: `{"version":1,"shortcuts":[{"label","command"}],"counts":{"<key>":n}}`. Rows with blank label or command, and counts that are not positive integers, are skipped. Pattern follows `~/sign-helper/src/main/java/dev/paraf0x/signhelper/history/Store.java`.

- [ ] Step 1: tests: round trip; 501st key drops least used; tie drops oldest; missing file → empty config; garbage file → empty config and `.broken-` file exists; one bad shortcut row skipped, others kept; negative count skipped.
- [ ] Step 2: run, fail, implement, pass.

### Task 5: Suggestions

**Files:** Create `core/Suggestions.java`, test `core/SuggestionsTest.java`.

**Interfaces — Produces:** `record Group(String template, int count, List<Line> lines)`, `record Line(String command, int count)`, `static List<Group> compute(Map<String,Integer> counts, List<Shortcut> shortcuts, int limit)`.

Algorithm (spec, "Calls made by Claude"): bucket keys by (root, word count). Placeholder tokens already in a key (`{text}`) are treated as fixed words. Per bucket, a position is variable when it has ≥3 distinct values. Group lines by their values at fixed positions; template = line with variable positions replaced by `{1}`, `{2}` in order. Group count = sum. Lines sorted by count desc, groups sorted by count desc, then template asc. Hide a group when `Placeholders.canonical(template)` equals the canonical form of any shortcut command; hide a line likewise; drop a group with no remaining lines and a hidden template. Return first `limit` groups.

- [ ] Step 1: tests:
  - `{tpa Steve:17, tpa Bob:5, tpa Al:1}` → one group `tpa {1}` count 23, lines in order Steve, Bob, Al.
  - `{tpa Steve:17, tpa Bob:5}` → two groups `tpa Steve`, `tpa Bob` (no placeholder below 3).
  - `{warp shop a:1, warp shop b:1, warp shop c:1, warp home a:1}` → `warp shop {1}` (3) and `warp home a` (1).
  - shortcut `/tpa {name}` hides template `tpa {1}` but keeps its lines.
  - limit 15 respected.
- [ ] Step 2: run, fail, implement, pass.

### Task 6: Client wiring — counting, sending, `/shortcuts`

**Files:** Modify `QuickCommandsClient.java`; create `client/Sender.java`, `client/ConfigHolder.java`.

**Interfaces:**
- Consumes: `CommandFilter.key`, `Store`, `Usage`.
- Produces: `ConfigHolder.get() -> Config`, `ConfigHolder.save()` (writes `FabricLoader.getConfigDir().resolve("quick-commands.json")`, catches and logs IO errors), `Sender.send(String command)` — normalizes, calls `Minecraft.getInstance().getConnection().sendCommand(cmd)` without `/`; no-op with log when not connected.

- [ ] Step 1: `ClientSendMessageEvents.COMMAND` → `CommandFilter.key` → `Usage.record` → save. Verify the event fires for commands sent by `sendCommand` from code; if it does not, `Sender.send` records explicitly (one count per send, never two — add a gametest check in Task 9).
- [ ] Step 2: `ClientCommandRegistrationCallback` registers `shortcuts`; executes by scheduling `setScreen(new SettingsScreen(null))` on the next client tick (Task 8 provides the screen; until then a placeholder screen is fine).
- [ ] Step 3: `scripts/build.sh` passes.

### Task 7: Inventory column

**Files:** Create `ui/ColumnLayout.java` (pure, tested), `ui/InventoryColumn.java`, `ui/PlaceholderDialog.java`, `ui/Theme.java`, mixin accessor `mixin/AbstractContainerScreenAccessor.java` (`leftPos`, `topPos`, `imageHeight`) if `leftPos` is not public in 26.3; test `ui/ColumnLayoutTest.java`.

**Interfaces — Produces:** `static List<Rect> ColumnLayout.place(int count, int anchorRight, int top, int screenHeight, int buttonW, int buttonH, int gap, int minLeft)` — fills downward from `top`, wraps to a new column further left when the next button passes `screenHeight - 4`; returns empty when any button would start left of `minLeft` (column hides). Count includes the gear button (last).

- [ ] Step 1: `ColumnLayoutTest`: 3 buttons fit in one column right-aligned at `anchorRight - 2`; 30 buttons wrap into 2 columns; not enough room returns empty.
- [ ] Step 2: `ScreenEvents.AFTER_INIT` for `InventoryScreen`: anchor = `leftPos` when recipe book hidden, else the recipe book's left edge; `minLeft` = 2. Re-layout each frame when the anchor changes (Review Focus 3).
- [ ] Step 3: Click without placeholders → `Sender.send`, button flashes accent color for 300 ms. With placeholders → `PlaceholderDialog`: one `EditBox` per `Placeholders.names`, Enter sends `Placeholders.fill` result when all trimmed values are non-empty, Esc closes, clicks outside are swallowed. Key routing as in `~/sign-helper` (`ScreenKeyboardEvents`, `InputConstants.KEY_*`).
- [ ] Step 4: Gear button opens `SettingsScreen` with the inventory as parent.
- [ ] Step 5: `scripts/build.sh` passes.

### Task 8: Settings screen

**Files:** Create `ui/SettingsScreen.java`.

**Interfaces — Consumes:** `ConfigHolder`, `Suggestions.compute(counts, shortcuts, 15)`, `Placeholders.proposeLabel`.

- [ ] Step 1: Left column "Buttons": rows with label and command `EditBox`es, up, down, delete; "+ New" adds an empty row. Blank rows are dropped on save.
- [ ] Step 2: Right column "Often used": groups with count, lines indented below, scrollable. Click on a template or line adds a row with `proposeLabel` and the command, focused for editing; the suggestion disappears.
- [ ] Step 3: Done and Esc save and return to the parent (null closes to game). Empty state for no counts: "Commands you send show up here."
- [ ] Step 4: `scripts/build.sh` passes.

### Task 9: Gametests and screenshots

**Files:** Modify `GameTestEntry.java`.

Scenarios (`scripts/gametest.sh <name>`, guiScale 2 and 4 via `-PguiScale`, 960 px height for scale 4 as in sign-helper):
- `inventory`: seed config with 4 shortcuts incl. `/tpa {name}`; open inventory; screenshot `inventory.png`. Check column rects right edge ≤ `leftPos`.
- `recipebook`: open inventory, toggle recipe book; screenshot `recipebook.png`; check column right edge ≤ book left edge.
- `send`: click a fixed button; check counts for its key went up by exactly 1.
- `dialog`: click `/tpa {name}`, screenshot `dialog.png`, type `Steve`, Enter; check count `tpa Steve` == 1.
- `settings`: seed counts from the Suggestions test data; run `/shortcuts` via chat; screenshot `settings.png`; check `shortcuts` key absent from counts.

- [ ] Step 1: implement; run each scenario at scale 2 and 4; all exit 0; PNGs in `build/gametest/`.
- [ ] Step 2: controller sends screenshots to Maksym before any release.

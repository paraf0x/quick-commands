# Quick Commands design

Client-only Fabric mod for Minecraft 26.3. It adds a column of small labeled buttons left of the survival inventory. A click sends a stored chat command. A settings screen opened with `/shortcuts` manages the buttons and suggests the commands used most.

Discussed with Maksym on 2026-11-18.

## Intent

Maksym types the same commands many times a day on Beacoland (`/home`, `/warp shop`, `/tpa <name>`). Typing them is slow and easy to mistype. The mod turns them into one click from the inventory, the screen that is open most of the time between actions anyway. Because the mod counts what he sends, it can show which commands are worth a button.

## Goals

- **Button column.** Buttons sit directly against the left edge of the inventory panel and move with it. When the recipe book is open, the column moves to the left screen edge so it does not cover the book. Each button shows its label. A column that does not fit the screen height continues in a second column further left.
- **Send.** A click on a button without placeholders sends the command right away. The button flashes briefly as feedback. The inventory stays open; a server GUI that opens in response replaces it as usual.
- **Placeholders.** A command may contain `{name}` placeholders (any name, for example `{1}` or `{player}`). Clicking such a button opens a small dialog with one text field per distinct placeholder name. Enter sends, Esc cancels. This mirrors the template dialog in Sign Helper.
- **Settings screen `/shortcuts`.** A client-side command, registered with Fabric's client command API, so the server never sees it. The screen has two columns:
  - Buttons: label and command per row; edit, delete, move up/down; "+ new".
  - Often used: suggestions from the usage counts (see below). A click on a suggestion creates a new button with a proposed label, which the user can edit before saving.
- **Edit shortcut.** A small gear button at the end of the column opens the same settings screen.
- **Usage counting.** Every command the player sends from the chat line counts, also commands sent by buttons. Only lines starting with `/` count; plain chat is never stored.
- **Suggestions (approach B).** Counts are grouped by the first word (the command root). Lines of one root with the same number of words are compared position by position: a position with at least 3 different values becomes a placeholder `{1}`, `{2}`, … The generalized template is shown with the sum of its lines' counts, and the concrete lines stay listed below it, so a fixed button like `/warp shop` is still possible.
  ```
  /tpa {1}          22×
     /tpa Steve     17×
     /tpa Bob        5×
  /warp {1}         60×
     /warp shop     41×
  ```
  Templates and lines that already have an identical button are hidden. Placeholders in a new button can be renamed (`{1}` to `{name}`).

## Non-goals

- Creative inventory, chests, other containers. Survival inventory (`InventoryScreen`) only.
- Hotkeys or a HUD outside the inventory.
- Reading the server's command tree for argument types (approach C, rejected: Beacoland's plugins report free text).
- Per-server button sets. Buttons and counts are global.
- Name completion inside the placeholder dialog.

## Anti-goals

- Storing anything sensitive. Auth commands are never counted: `/login`, `/l`, `/register`, `/reg`, `/changepassword`, `/changepw`, `/2fa`, `/log`, `/cp`, `/changepass`, `/unregister`, `/unreg`, `/logar`, `/registrar` and their namespaced forms (`/authme:login`) are dropped before counting.
- Storing private message text (decided by Maksym, option a). For message commands only the recipient is kept and the rest becomes `{text}` before counting: `/msg`, `/tell`, `/w`, `/whisper`, `/m`, `/t`, `/pm`, `/emsg`, `/etell`, `/ewhisper`, `/epm`, `/teammsg`, `/tm` keep root plus first argument (`/msg Steve {text}`); `/r`, `/reply`, `/er`, `/ereply` keep only the root (`/r {text}`); `/mail send` keeps `mail send <name>` (`/mail send Steve {text}`). Namespaced forms (`/essentials:msg`) are handled the same way.
- Sending a command the player did not click. No macros, no repeat, no timers. One click sends exactly one command.

## Constraints

- Fabric, Minecraft 26.3, loader 0.19.5, Loom 1.18-SNAPSHOT, fabric_version 0.160.7+26.3, Java 25. Same Gradle setup, `scripts/build.sh`, `scripts/gametest.sh` and release flow as `~/sign-helper`.
- Commands are sent through the client's normal command path (`ClientPacketListener.sendCommand`, slash removed), so signed-command and chat rules work as if typed.
- Must not overlap other mods' widgets right of the inventory (Maksym has mods there). Left side only.
- UI follows `~/.claude/ux-principles.md`: Fitts (buttons at the inventory edge, full button area clickable), Hick (one action per button), Miller (suggestion list shows the top 15 groups, scrolls), Jakob (Esc/Enter like vanilla), feedback (flash on send), one accent color. Calm look like Sign Helper 0.2.0.
- Storage: `config/quick-commands.json` with format version, the button list (`label`, `command`) and the usage counts. Counts keep at most 500 distinct lines; on overflow the least used line is dropped. Atomic writes (temp file and move); a broken file is renamed to `.broken-<millis>` and the mod starts empty, as in Sign Helper.
- Before release, Maksym sees in-game screenshots from the gametest client: inventory with buttons, inventory with recipe book open, settings screen with suggestions, placeholder dialog, at GUI scale 2 and 4.

## Approaches for suggestions

- A: count exact lines only; the user adds placeholders by hand. Simple, never wrong, but leaves all generalizing to the user.
- **B, chosen by Maksym:** group by command root and detect positions with at least 3 different values; show template plus concrete lines. Can guess wrong, but nothing happens without a click.
- C: use the server's Brigadier command tree to find player arguments. Most precise in theory; unreliable on plugin servers.

## Calls made by Claude

- Mod ID `quick-commands`, package `dev.paraf0x.quickcommands`, repo `paraf0x/quick-commands` (private).
- Label proposed for a suggestion: the command without slash and placeholders, first letter upper case, for example `/warp shop` becomes "Warp shop", `/tpa {1}` becomes "Tpa".
- Buttons are global, not per server.
- Threshold 3 distinct values for a placeholder; top 15 groups shown.
- Gear button at the end of the column as a second way into settings.

- Counting hooks the commands that actually go to the server (`ClientSendMessageEvents.COMMAND`, after the client command dispatch). `/shortcuts` and other client-side commands never count. Button sends go through the same path and count too.
- Count keys are normalized: leading `/` removed, repeated and trailing spaces collapsed. Case stays.
- Grouping algorithm: for each root and word count, a position is variable when it has at least 3 distinct values across all lines of that root and word count. Lines are then grouped by their values at the fixed positions, so `/warp shop {1}` and `/warp home {1}` are two templates. Each line belongs to exactly one group. A group with no variable position is just the concrete line.
- Placeholder substitution: each distinct name is asked once and substituted everywhere. Values are trimmed; an empty field keeps Enter disabled. A value may contain spaces. Text with unbalanced braces is sent literally; only `{word}` with letters, digits or `_` counts as a placeholder.
- "Identical button" for hiding suggestions: compare after renaming placeholders to `{1}`, `{2}` in order of appearance, so a renamed `/tpa {name}` button still hides the `/tpa {1}` suggestion.
- When the window is too narrow for the column next to the inventory (and the recipe book), the column hides. `/shortcuts` still works.

## Left to the builder

- Exact button size and spacing, label truncation, column width.
- Settings screen layout details within the two-column structure.
- How the flash and the dialog look, as long as they match the calm Sign Helper style.

paraf0x Commands puts a column of buttons to the left of your inventory. Each button sends one saved command, for example `/home`, `/spawn` or `/warp shop`. It is a client-side mod for servers where you type the same commands all day.

## Buttons

Open your inventory and the buttons are on the left. The last button, Edit, opens the settings screen. With the recipe book open, the column moves with the inventory so nothing overlaps.

## The /shortcuts menu

Type `/shortcuts` in chat, or click Edit. In the menu you add, rename, reorder and remove buttons. Each button has a label and a command.

The right side shows suggestions built from commands you actually sent. Commands that differ only in one value are grouped, so `tpa Steve`, `tpa Alex` and `tpa Sam` show up as one suggestion, `tpa {1}`. Suggestions you already have as a button are hidden.

## Placeholders

Write `{name}` or `{text}` inside a command, for example `tpa {name}` or `msg Steve {text}`. Clicking the button opens a small dialog that asks for each value, then sends the finished command. Any other braces are sent as plain text.

## What is stored

- Your buttons and the command counts behind the suggestions are saved in the mod's config file on your computer.
- The text of private messages is never stored. A command like `/msg Steve hello` is counted as `msg Steve {text}`, without `hello`.
- Authentication commands are never counted: `/login`, `/register`, `/changepassword`, `/2fa` and their short and namespaced forms such as `/authme:login`. Passwords do not reach the suggestions or the config.
- Nothing is sent anywhere. The mod makes no network requests of its own.

## Compatibility

- Minecraft 26.3, Fabric Loader 0.19.5 or newer, Java 25.
- Requires Fabric API.
- Client only. Do not install it on a server.
- Works in Lunar Client.

## Source and issues

Source and bug reports are on [GitHub](https://github.com/paraf0x/quick-commands). The mod id is still `quick-commands`, so configs from earlier versions keep working.

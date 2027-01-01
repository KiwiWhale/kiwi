# Troubleshooting

Find the message your bot printed below.

## `Missing configuration 'discord.token'`

Put `discord.token` in `kiwi.properties` in the working directory, or set the `DISCORD_TOKEN` environment variable.

## Commands don't show up

- Invite the bot with the `bot` and `applications.commands` scopes.
- Set `discord.devGuild` while developing. Global commands can take a while to appear.

## `Disallowed intents`

The bot listens for something privileged, such as message content or members. Enable that intent in the Discord
Developer Portal under **Bot**.

## `Voice needs libdave`

Put the library in `./lib`, or set `kiwi.voice.libdave` to the file. See [Voice](voice.md).

## `Playing this needs ffmpeg`

Anything that is not Ogg Opus goes through ffmpeg. On a Mac, run `brew install ffmpeg`.

## `ffmpeg could not read the audio`

The file is not audio that ffmpeg understands, or the download is incomplete. Check it with `ffprobe file.mp3`.

## The voice module is missing

`kiwi-voice` is only part of the build on Java 22 or newer. Check `java -version`.

## `Switch these on before the bot can connect`

The bot asks for a privileged intent that is off in the Developer Portal. Open the address in the message and turn on
the switches it names.

## Debug mode

`kiwi.debug=true` (or `KIWI_DEBUG=true`) prints each gateway event, request to Discord and interaction, with how long it
took and how it ended. Tokens and what users typed are not printed.

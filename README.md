<div align="center">
  <img src="src/main/resources/assets/soundsync/icon.png" alt="Sound Sync icon" width="80">
  <h1>Sound Sync</h1>
  <p>Client side music player mod for Minecraft Fabric with synced lyrics, a 10 band equalizer, and a custom HUD.</p>

  <a href="https://github.com/Rijzzz/sound-sync-fabric/actions/workflows/build.yml"><img src="https://github.com/Rijzzz/sound-sync-fabric/actions/workflows/build.yml/badge.svg" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Minecraft-26.2-62B47A" alt="Minecraft 26.2">
  <a href="https://discord.gg/asPJ4qgs8q"><img src="https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white" alt="Discord"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License"></a>
</div>

<br>

![Sound Sync Now Playing screen](assets/now-playing.png)

Sound Sync plays music inside Minecraft from YouTube, Spotify links, SoundCloud, radio streams, direct audio URLs, and local files on your PC.

It runs only on the client. Nothing needs to be installed on a server, and it works in singleplayer and multiplayer.

## Screenshots

### Effects (filters dropdown and equalizer)

![Sound Sync Effects filters dropdown and equalizer](assets/effects.png)

### Synced lyrics

![Sound Sync synced lyrics](assets/lyrics.png)

### In game HUD and settings

![Sound Sync full card HUD in game](assets/hud.png)

![Sound Sync HUD settings](assets/settings.png)

## Install

1. Install Fabric Loader (`0.19.3` or newer) for Minecraft `26.2` (requires Java `25`).
2. Put Fabric API (`0.161.2+26.2` or newer) in your `mods` folder.
3. Download `sound-sync-x.x.x.jar` from GitHub Releases (or build it from source) and put it in your `mods` folder.
4. Optionally add Mod Menu (`18.0.2` or newer) if you want to open Sound Sync from the Mods screen.
5. Start the game. On first launch, Sound Sync downloads `yt-dlp` (and `ffmpeg` on Windows) into `config/soundsync/bin/`.

## Build from source

```bash
./gradlew spotlessCheck checkstyleMain checkstyleTest test build
```

On Windows PowerShell, use `.\gradlew.bat`. The built jar is saved to `build/libs/sound-sync-x.x.x.jar`.

## Quick start

Every keybind starts unbound so nothing conflicts with your existing controls.

1. Open Options > Controls > Sound Sync and bind whichever keys you want, such as Open player, Play or pause, or Skip track.
2. Press your Open player key, or type `/soundsync` in chat.
3. Open Search, type a song name or paste a link, and press Play.

You can also start a song straight from chat:

```text
/soundsync play lofi beats
```

## Tabs

### Now Playing

Shows cover art, spectrum bars tinted to the cover art color, and the next song in queue. Drag the progress bar to seek. From here you can use Previous, Play or Pause, Skip, Stop, toggle Loop or Autoplay, set a sleep timer, like a track, or drag volume up to 200%. If SponsorBlock skips a segment, click Undo skip to go back.

### Search

Type a song name to see live suggestions, or paste a YouTube, Spotify, SoundCloud, or direct audio link. Toggle between YT and SC, then click Play, Play next, or Queue.

### Queue

Lists upcoming songs. You can jump straight to a song, reorder songs up or down, remove entries, shuffle, clear the queue, or save the queue as a playlist.

### Lyrics

Shows lyrics for the current song, or lets you search any song manually. When timed lyrics exist, the active line is marked as the song plays and clicking a line jumps to that timestamp.

### Library

Splits saved music into five views: Favorites, History, Playlists, Radio, and Local files.

Playlists can be created, played, deleted, exported to `.m3u` files in your home folder, or updated with the current song. Add live Icecast or HTTP stream URLs under Radio and delete saved stations when you no longer need them. Under Local files, enter a folder path or an `.m3u` file path to play MP3, FLAC, OGG, WAV, M4A, or Opus files from disk, including offline.

### Effects

Click the Filters dropdown to open a grid of 15 stackable audio filters: Bass boost, Nightcore, Vaporwave, 8D, Karaoke, Echo, Surround, Tremolo, Flanger, Gate, Haas, Reverse, Compressor, Phaser, and Earwax. Active filters show a dot inside their tile, `Esc` closes the dropdown, and Clear turns them all off.

Below the dropdown is a 10 band equalizer box with presets (`flat`, `bass`, `treble`, `vocal`, `electronic`, `rock`, `acoustic`). The matching preset lights up, each slider shows its dB value above and frequency below, and a center guide marks `0 dB`. Bottom buttons control speed, pitch, crossfade length, loudness normalization, and output device.

### Settings

Settings are split into four sections:

- Interface covers theme (`Graphite`, `Obsidian`, `High contrast`, `Vanilla`), cover art accent color, GUI scale, reduced motion, muting vanilla music while Sound Sync plays, resuming the last queue on startup, SoundCloud fallback, max volume (`100%` or `200%`), and enabling the `/music` command alias (takes effect after restart).
- HUD turns the mini player on or off, picks its style, corner, scale, opacity, and visible parts (including next track), and opens the position editor.
- Privacy and network has offline mode, proxy URL (`http://` or `socks5h://`), a strict proxy kill switch, and toggles for search suggestions, lyrics lookup, SponsorBlock, remote cover art, and `yt-dlp` updates.
- Tools holds optional paths for YouTube cookies, a YouTube PO token, custom `yt-dlp` or `ffmpeg` binaries, and your default local music folder. It also shows tool status and lets you recheck or update `yt-dlp`.

## Mini player (HUD)

Open Settings > HUD and click Edit HUD position, or bind Toggle HUD in Controls.

1. Drag the box anywhere on screen.
2. Scroll the mouse wheel to resize it.
3. Click the style button to cycle between Compact pill, Full card, Vinyl disc, Mini visualizer, Lyrics strip, and Minimal text.
4. Click Done or press `Esc` to save.

The HUD hides when you press `F1`.

## Commands

All commands run on your client only and are never sent to the game server. If you turn on the `/music` alias in Settings > Interface and restart, these commands work under `/music` too.

| Command | Action |
| :--- | :--- |
| `/soundsync` | Open the player window |
| `/soundsync play <song or link>` | Play a song, playlist, or link |
| `/soundsync playnext <song or link>` | Put a song next in the queue |
| `/soundsync pause` | Pause playback |
| `/soundsync resume` | Resume playback |
| `/soundsync skip` | Skip to the next song |
| `/soundsync prev` | Go to the previous song or restart the current one |
| `/soundsync stop` | Stop playback and clear the queue |
| `/soundsync seek 1:30` | Jump to a timestamp (seconds like `90` work too) |
| `/soundsync volume 80` | Set volume from `0` to `200` |
| `/soundsync loop track` | Set repeat mode (`off`, `track`, or `queue`) |
| `/soundsync autoplay` | Toggle related song autoplay |
| `/soundsync filter bassboost` | Toggle a filter (`clear` turns all off) |
| `/soundsync queue` | Print current song and queue count |
| `/soundsync remove 2` | Remove item 2 from the queue |
| `/soundsync move 3 1` | Move item 3 to spot 1 |
| `/soundsync jump 4` | Jump to item 4 |
| `/soundsync shuffle` | Shuffle upcoming songs |
| `/soundsync clear` | Clear upcoming songs |
| `/soundsync lyrics` | Print the current lyric line |
| `/soundsync hud` | Show or hide the HUD |
| `/soundsync sleep 30` | Stop after 30 minutes (`track` stops after this song, `off` cancels) |
| `/soundsync fav` | Add or remove the current song from Favorites |
| `/soundsync offline` | Toggle offline mode |
| `/soundsync status` | Print playback state, count played, and tool status |
| `/soundsync help` | List commands in chat |

## Privacy and safety

Sound Sync does not send packets, songs, links, or chat messages to any Minecraft server. It has no analytics, no tracking, and no login.

Servers and other players cannot see your music or IP through Sound Sync. Sites you fetch audio, lyrics, or cover art from see your normal IP on a direct connection, the same as opening them in a browser. To hide your IP from those sites, use a VPN or set a proxy in Settings > Privacy and network and enable the strict proxy kill switch.

Sound Sync only plays audio on your PC, though servers like Hypixel still treat all third party mods as use at your own risk.

## Troubleshooting

- No sound: Check the volume slider in Now Playing and confirm both `yt-dlp` and `ffmpeg` show as ready in Settings > Tools. If you use headphones, pick them with the device button in Effects.
- YouTube asks to sign in or blocks requests: Export YouTube cookies to a `cookies.txt` file, enter the path under Settings > Tools > Cookies file path, and click Save. Keeping SoundCloud fallback on in Settings also helps when YouTube fails.
- Resource packs or server switches: Sound Sync uses its own audio output instead of Minecraft's sound engine, so pressing `F3+T` or changing servers does not stop playback.
- Minecraft music plays over songs: Turn on Mute vanilla music under Settings > Interface. Your original Minecraft music volume is restored when playback stops or the game closes.
- Where data lives: Settings, playlists, favorites, history, and downloaded tools are stored in `config/soundsync/` inside your Minecraft folder.
- Missing `ffmpeg` on macOS or Linux: Install `ffmpeg` with your package manager (such as Homebrew or `apt`), or point to the binary in Settings > Tools.

## Disclaimer

Sound Sync is a non commercial, open source, client side audio player. It does not host, store, mirror, reupload, or distribute any audio, video, or lyrics files, and it does not bundle `yt-dlp` or `ffmpeg` inside the mod jar. All media is fetched and played directly on your own computer from the links you choose or from your local files.

This project is provided as is with no warranty of any kind, as stated in the [MIT License](LICENSE). Nothing here is legal advice. You are solely responsible for ensuring your use follows the copyright laws that apply to you (including India's Copyright Act, 1957 and the Information Technology Act, 2000 where applicable) as well as the terms of service of any website or service you access, such as YouTube, Spotify, SoundCloud, LRCLIB, or SponsorBlock.

Sound Sync does not use private or hardcoded API keys for YouTube or Spotify, and is not affiliated with, endorsed by, or sponsored by Mojang, Microsoft, YouTube, Spotify, SoundCloud, LRCLIB, or SponsorBlock.

## Contributing and security

See [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request, and [SECURITY.md](SECURITY.md) to report security bugs privately.

## License

MIT License. See [LICENSE](LICENSE).

<div align="center">
  <img src="assets/logo-spin.gif" alt="Sound Sync icon" width="84" height="84">
  <h1>Sound Sync</h1>
  <p>Client side music and video player mod for Minecraft Fabric with synced lyrics, a 10 band equalizer, audio filters, and HUD overlays.</p>

  <a href="https://github.com/Rijzzz/sound-sync-fabric/actions/workflows/build.yml"><img src="https://github.com/Rijzzz/sound-sync-fabric/actions/workflows/build.yml/badge.svg" alt="Build status"></a>
  <a href="https://github.com/Rijzzz/sound-sync-fabric/releases/latest"><img src="https://img.shields.io/github/v/release/Rijzzz/sound-sync-fabric?label=Release" alt="Latest release"></a>
  <a href="https://discord.gg/asPJ4qgs8q"><img src="https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white" alt="Discord"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License"></a>
</div>

<br>

<p align="center">
  <img src="assets/showcase.gif" alt="Sound Sync walkthrough" width="740" height="416">
</p>

<p align="center">
  <a href="assets/showcase.mp4">Watch full 1920x1080 MP4 with audio</a>
  <br>
  <sub>Music in the video: Sascha Ende, <a href="https://ende.app/en">ende.app</a> (CC BY 4.0).</sub>
</p>

<br>

Sound Sync plays music and optional video inside Minecraft from YouTube, Spotify links, SoundCloud, radio streams, direct audio URLs, and local files. It runs only on the client, works in singleplayer and multiplayer, and needs nothing installed on a server.

## Why Sound Sync?

* **Stay in the game**: Search, queue, seek, read synced lyrics, and switch tracks without alt tabbing to a browser.
* **Works on any server**: Runs strictly on the client, so you can join singleplayer worlds, Realms, or multiplayer servers without installing anything on the server side.
* **Separate audio output**: Plays through its own audio device, so `F3+T` resource pack reloads and server switches do not cut your music. You can send music to headphones and game audio to speakers.
* **Optional floating video**: Starts turned off until you want it. Place and resize a video box anywhere on your screen, or play inside the player window and pop it out when you close the menu.
* **Private by default**: No login, no tracking, no analytics, plus an offline mode and a proxy with a strict kill switch.

## Install

1. Install Fabric Loader (`0.19.3` or newer) for Minecraft `26.2` (requires Java `25`).
2. Add Fabric API (`0.161.2+26.2` or newer) to your `mods` folder.
3. Download `sound-sync-x.x.x.jar` from [GitHub Releases](https://github.com/Rijzzz/sound-sync-fabric/releases/latest) and place it in your `mods` folder.
4. Optionally add Mod Menu (`18.0.2` or newer) to open Sound Sync from the Mods screen.
5. Launch the game. First launch downloads `yt-dlp` (and `ffmpeg` on Windows) into `config/soundsync/bin/`.

## Quick start

Every keybind starts unbound so nothing conflicts with your controls.

1. Open Options > Controls > Sound Sync and bind keys like Open player, Play or pause, or Toggle video.
2. Press your Open player key or type `/soundsync` in chat.
3. Search for a song or paste a link and press Play.

```text
/soundsync play lofi beats
/soundsync video toggle
```

## Features

* **Now Playing**: Cover art or live video, spectrum bars tinted to the cover art, theater mode, seek bar, loop and sleep dropdowns, autoplay, favorites, volume up to `200%`, and SponsorBlock undo.
* **Search**: Live suggestions, YouTube or SoundCloud toggle, direct links, and Play, Play next, or Queue actions.
* **Queue**: Jump, reorder, remove, shuffle, clear, or save upcoming tracks as a playlist.
* **Lyrics**: Timed LRCLIB lyrics with click to seek and manual lookup.
* **Library**: Favorites, History, Playlists (`.m3u` export), Radio streams, and offline local folders or `.m3u` files (`.mp3`, `.flac`, `.ogg`, `.wav`, `.m4a`, `.opus`, `.mp4`, `.mkv`, `.mov`, `.avi`, `.webm`).
* **Effects**: 15 stackable audio filters in a dropdown, a 10 band equalizer with 7 presets (`flat`, `bass`, `treble`, `vocal`, `electronic`, `rock`, `acoustic`), speed, pitch, fade, loudness normalize, and output device picker.
* **HUD and quick bar**: 6 HUD styles (`Compact pill`, `Full card`, `Vinyl disc`, `Mini visualizer`, `Lyrics strip`, `Minimal text`), draggable editor, scroll to resize, and a compact search bar. Hides on `F1`.
* **Video**: Starts off until enabled. Picks `Auto (Max)` quality up to `8K` with automatic fallback to the highest stream available, `Source (Max)` frame rate, drag and resize editor, pop out on close, and render cap options.
* **Settings**: Split across Interface (themes, scale, mute vanilla music, `/music` alias), HUD, Video, Privacy and network (offline mode, proxy with strict kill switch, toggles for remote lookups), and Tools (cookies, PO token, binary paths, status checks).

<details>
<summary><strong>Keybinds and screen controls</strong></summary>

<br>

All 13 keybinds in Options > Controls > Sound Sync start unbound:

| Keybind | Action |
| :--- | :--- |
| Open player | Open the main Sound Sync window |
| Toggle quick bar | Open the compact search and playback bar |
| Play or pause | Toggle playback |
| Skip track | Skip to the next song |
| Previous track | Go back or restart the current song |
| Volume up | Raise volume by `5%` |
| Volume down | Lower volume by `5%` |
| Toggle HUD | Show or hide the mini player |
| Toggle lyrics strip | Switch between Lyrics strip and Compact pill |
| Like current track | Add or remove from Favorites |
| Toggle video | Switch video between Off and Both |
| Pop out video | Switch video between HUD and GUI |
| Edit video box | Open the floating video box editor |

Inside Sound Sync screens: `Space` plays or pauses when no text field is focused, `Enter` runs search, `Esc` closes dropdowns or saves and exits editors, and the scroll wheel scrolls lists or scales inside editors.

</details>

<details>
<summary><strong>More screenshots</strong></summary>

<br>

<p align="center">
  <img src="assets/queue.png" alt="Sound Sync Queue tab showing three queued tracks with Play, move up, move down, Remove, Shuffle, Save as playlist, and Clear controls" width="408" height="230">
  &nbsp;&nbsp;
  <img src="assets/minibar.png" alt="Sound Sync quick mini bar with a search input, Play button, current track title, timestamp, and Previous, Pause, Skip, Stop, and Now Playing controls over blurred Minecraft gameplay" width="408" height="230">
</p>

<p align="center">
  <img src="assets/settings.png" alt="Sound Sync Settings tabs side by side showing HUD options like style and scale on the left and Video options with the Quality dropdown open up to 8K 4320p on the right" width="828" height="258">
</p>

<p align="center">
  <img src="assets/library.png" alt="Sound Sync Library Playlists tab with a new playlist field and Play, Add, Export M3U, and Delete buttons for Chill Builds and Redstone Mix" width="520" height="329">
</p>

</details>

<details>
<summary><strong>All commands (client only)</strong></summary>

<br>

Commands run locally and are never sent to the server. Enable the `/music` alias in Settings > Interface and restart to use `/music` too.

| Command | Action |
| :--- | :--- |
| `/soundsync` | Open the player window |
| `/soundsync play <song or link>` | Play a song, playlist, link, or local path |
| `/soundsync playnext <song or link>` | Put a song next in the queue |
| `/soundsync pause` | Pause playback |
| `/soundsync resume` | Resume playback |
| `/soundsync skip` | Skip to the next song |
| `/soundsync prev` | Go back or restart the current song |
| `/soundsync stop` | Stop playback and clear the queue |
| `/soundsync seek 1:30` | Jump to a timestamp (`90` also works) |
| `/soundsync volume 80` | Set volume from `0` to `200` |
| `/soundsync loop track` | Set repeat mode (`off`, `track`, `queue`) |
| `/soundsync autoplay` | Toggle related song autoplay |
| `/soundsync filter bassboost` | Toggle a filter (`clear` or `none` turns all off) |
| `/soundsync queue` | Print current song and queue count |
| `/soundsync remove 2` | Remove item 2 from the queue |
| `/soundsync move 3 1` | Move item 3 to spot 1 |
| `/soundsync jump 4` | Jump to item 4 |
| `/soundsync shuffle` | Shuffle upcoming songs |
| `/soundsync clear` | Clear upcoming songs |
| `/soundsync lyrics` | Print the current lyric line |
| `/soundsync hud` | Show or hide the HUD |
| `/soundsync sleep 30` | Stop after 30 minutes (`track` or `off`) |
| `/soundsync fav` | Add or remove current song from Favorites |
| `/soundsync video` | Toggle video mode |
| `/soundsync video <mode>` | Set `on`, `off`, `hud`, `gui`, `both`, `toggle`, or `edit` |
| `/soundsync video quality <tier>` | Set `auto`, `8k`, `4k`, `1440`, `1080`, `720`, `480`, `360`, `240`, `144` |
| `/soundsync video fps <rate>` | Set `source`, `60`, `50`, `30`, `24`, `15` |
| `/soundsync video cap <cap>` | Set `window`, `720`, `1080`, `1440`, `4k`, `native` |
| `/soundsync video fit <mode>` | Set `fit`, `fill`, `stretch` |
| `/soundsync video opacity <20-100>` | Set video overlay opacity percentage |
| `/soundsync offline` | Toggle offline mode |
| `/soundsync status` | Print playback state, count played, and tool status |
| `/soundsync help` | List commands in chat |

</details>

## Frequently asked questions

### Does Sound Sync need to be installed on a Minecraft server?

No. Sound Sync is strictly client side and works in singleplayer, Realms, and any multiplayer server without server installation.

### Can Sound Sync get me banned on Hypixel or other servers?

Sound Sync does not send mod packets, songs, links, or chat commands to Minecraft servers. Even so, servers like Hypixel treat all client mods as use at your own risk, so check each server's rules before joining.

### How does Sound Sync handle video quality if a video is not 8K?

`Auto (Max)` requests the highest available stream up to `8K` (`4320p`) and matches the source frame rate. If you pick a higher tier than the video offers, Sound Sync drops automatically to the highest resolution that exists for that video.

### Can I play local music and videos offline?

Yes. Turn on Offline mode in Settings > Privacy and network or run `/soundsync offline`. You can load local folders and `.m3u` files containing `.mp3`, `.flac`, `.ogg`, `.wav`, `.m4a`, `.opus`, `.mp4`, `.mkv`, `.mov`, `.avi`, or `.webm`.

### Do resource pack reloads or server switches interrupt playback?

No. Sound Sync uses a separate audio output outside Minecraft's own sound settings, so `F3+T` reloads and switching worlds or servers do not stop the track.

### Where are my settings, playlists, and downloaded tools stored?

All configuration files, favorites, playlists, history, and downloaded tools stay inside `config/soundsync/` in your Minecraft game folder.

## Privacy and safety

Sound Sync does not send packets, songs, links, or chat messages to any Minecraft server. It has no analytics, no tracking, and no login.

Servers and other players cannot see your music or IP through Sound Sync. Sites you fetch media, lyrics, or cover art from see your normal IP on a direct connection, the same as opening them in a browser. To hide your IP from those sites, use a VPN or set a proxy with the strict kill switch in Settings > Privacy and network.

Servers like Hypixel treat all third party mods as use at your own risk.

## Troubleshooting

### `ffmpeg is missing`

On Windows, wait for the first launch download to finish or press Check tools in Settings > Tools. On macOS or Linux, install `ffmpeg` through Homebrew or `apt`, or set its path in Settings > Tools.

### `yt-dlp is missing`

Run Check tools or Update yt-dlp in Settings > Tools. If your network blocks the automatic download, place `yt-dlp` in `config/soundsync/bin/` or set its path in Settings > Tools.

### `YouTube blocked request; set cookies or proxy` or `Age restricted track; cookies required`

Export your browser cookies to a `cookies.txt` file, set the path in Settings > Tools, and press Save. You can also turn on SoundCloud fallback or configure a proxy in Settings > Privacy and network. Never share your `cookies.txt` file or proxy URL in GitHub issues.

### `Video is falling behind; try a lower quality or render cap`

Video starts turned off until you enable it in Settings > Video or Now Playing. Lower Quality, Frame rate, or Render cap in Settings > Video. Setting Render cap to `Match window` stops decoding pixels larger than your floating box.

### `Audio output device unavailable` or no sound

Check the volume slider in Now Playing, confirm `yt-dlp` and `ffmpeg` both show `Ready` in Settings > Tools, and pick a working output device in Effects.

### Vanilla Minecraft music plays at the same time

Turn on Mute vanilla music under Settings > Interface. Your original Minecraft music volume returns when playback stops or when you close the game.

### `Proxy is required or failed` or `Offline mode is on`

Check that your proxy URL uses `http` or `socks5h` and is reachable, or turn off Strict proxy kill switch and Offline mode in Settings > Privacy and network.

## Build and contribute

```bash
./gradlew spotlessCheck checkstyleMain checkstyleTest test build
```

On Windows PowerShell, use `.\gradlew.bat`. The built jar is saved to `build/libs/sound-sync-x.x.x.jar`. See [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request, and [SECURITY.md](SECURITY.md) to report security bugs privately.

## Disclaimer

Sound Sync is a non commercial, open source, client side audio and video player. It does not host, store, mirror, reupload, or distribute any audio, video, or lyrics files, and it does not bundle `yt-dlp` or `ffmpeg` inside the mod jar. All media is fetched and played on your own computer from the links you choose or from your local files.

This project is provided as is with no warranty of any kind, as stated in the [MIT License](LICENSE). Nothing here is legal advice. You are responsible for making sure your use follows the copyright laws that apply to you (including India's Copyright Act, 1957 and the Information Technology Act, 2000 where applicable) as well as the terms of service of any website or service you access, such as YouTube, Spotify, SoundCloud, LRCLIB, or SponsorBlock.

Sound Sync does not use private or hardcoded API keys for YouTube or Spotify, and is not affiliated with, endorsed by, or sponsored by Mojang, Microsoft, YouTube, Spotify, SoundCloud, LRCLIB, or SponsorBlock.

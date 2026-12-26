# Contributing

## Setup

1. Fork the repo
2. Clone it: `git clone https://github.com/Rijzzz/sound-sync-fabric.git`
3. Open it in your preferred IDE
4. Run `./gradlew build` to make sure it works

## Making a PR

1. Create a branch off the latest: `git checkout -b fix/your-fix-name`
2. Make your changes and test them in game
3. Commit with a clear message describing what you changed
4. Push and open a Pull Request

## Before opening a pull request

* Keep the mod client only. Do not send custom packets or chat commands to servers.
* Put all user facing text in [en_us.json](src/main/resources/assets/soundsync/lang/en_us.json).
* Keep imports at the top of Java files.
* Run the checks locally before pushing:

```bash
./gradlew spotlessApply spotlessCheck checkstyleMain checkstyleTest test build
```

On Windows PowerShell:

```powershell
.\gradlew.bat spotlessApply spotlessCheck checkstyleMain checkstyleTest test build
```

## Commits and issues

* Keep commits small with short, clear messages.
* Never include proxy URLs, cookies, tokens, or personal paths in issues or pull requests.

## Translations

Want to add a language?

1. Copy `src/main/resources/assets/soundsync/lang/en_us.json`
2. Rename it to your language code (for example `de_de.json` or `fr_fr.json`)
3. Translate the values, not the keys
4. Open a PR

## Have an idea?

[Open an issue](https://github.com/Rijzzz/sound-sync-fabric/issues/new) and share your idea.

## Found a bug?

[Open an issue](https://github.com/Rijzzz/sound-sync-fabric/issues/new) and tell us:

* What happened
* What you expected
* How to reproduce it
* Your Minecraft version and mod version

## Questions?

[Join the Discord](https://discord.gg/asPJ4qgs8q) if you need help or want to discuss something before opening a PR.

## License

By contributing, you agree your code will be licensed under the [MIT License](https://github.com/Rijzzz/sound-sync-fabric/blob/main/LICENSE).

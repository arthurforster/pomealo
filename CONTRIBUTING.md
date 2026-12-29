# Contributing

Thank you for helping! Bug reports, ideas and pull requests are welcome, in English or German.

## Reporting a bug

Please include your Pomealo version (at the bottom of the last tab), your Mealie version, your phone and Android version, and the steps that lead to the problem. Never post passwords, API tokens or the address of your server.

## Changing code

1. Build and test locally: `./gradlew :app:assembleDebug :app:testDebugUnitTest`
2. Keep network calls in `data`. They take and return plain Kotlin types and know nothing about the interface.
3. Use the springs in `ui/motion` instead of fixed durations. The reasoning is in [ANIMATIONEN.md](ANIMATIONEN.md).
4. Put logic that can be tested without a phone into its own class and add a test, as in `FruitPhysics.kt`.
5. New Mealie call? Run `python3 werkzeuge/api-abgleich.py <server>`. If older servers don't have it, add an entry to `Feature` in `ServerVersion.kt`.
6. Describe what users will notice in [CHANGELOG.md](CHANGELOG.md).

Comments should explain why something is the way it is, not repeat what the code says.

By contributing you agree that your work is released under the [GPL-3.0](LICENSE).

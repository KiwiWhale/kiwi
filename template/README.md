# My bot

A starting point for a bot made with [kiwi](https://github.com/KiwiWhale/kiwi). Copy this folder and rename it.

```bash
cp kiwi.properties.example kiwi.properties   # then put your token in it
./gradlew run
./gradlew test                               # needs no token
```

Never commit `kiwi.properties`.

Until kiwi 0.1.0 is on Maven Central, run `./gradlew publishToMavenLocal` in the kiwi repository and remove the `//`
in front of `mavenLocal()` in `settings.gradle.kts`.

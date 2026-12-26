# My bot

A starting point for a bot made with [kiwi](https://github.com/KiwiWhale/kiwi). Copy this folder and rename it.

```bash
cp .env.example .env      # then put your token in it
./gradlew run
./gradlew test            # needs no token
```

To run it elsewhere, build one jar with everything in it and start it next to your `.env`:

```bash
./gradlew shadowJar
java -jar build/libs/*-all.jar
```

Never commit `.env`. Other settings can go in `kiwi.properties` (see `kiwi.properties.example`).

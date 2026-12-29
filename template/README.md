# My bot

A starting point for a bot made with [kiwi](https://github.com/KiwiWhale/kiwi). Copy this folder and rename it.

```bash
cp .env.example .env      # then put your token in it
./gradlew run
./gradlew -t classes      # in a second terminal: the bot restarts after each change
./gradlew test            # needs no token
./gradlew test -Pfilter=ping   # some of them
```

To run it elsewhere, build one jar with everything in it and start it next to your `.env`:

```bash
./gradlew shadowJar
java -jar build/libs/*-all.jar
```

Or with Docker:

```bash
docker build -t my-bot .
docker run -d --env-file .env -v my-bot-data:/app/data my-bot
```

Never commit `.env`. Other settings can go in `kiwi.properties` (see `kiwi.properties.example`).

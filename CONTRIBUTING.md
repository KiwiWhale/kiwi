# Contributing

[한국어](CONTRIBUTING.ko.md)

1. Open an issue before large changes.
2. Use JDK 21 or newer and run `./gradlew build`. Jars go to `target/`.
3. Add a test for every behaviour change.
   Within 3.x the public API only grows: after adding to it run `./gradlew updateKotlinAbi` and commit the `api/` files.
4. Keep comments short and only where the code cannot explain itself.
5. Update `docs` in both English and Korean.
6. Packages are by role. Annotations go in the module's `annotation` package, and a new file goes next to what it works with.

IntelliJ plugin: `cd kiwi-intellij && ./gradlew buildPlugin` (JDK 25). The zip goes to `target/`.

Documentation: `cd website && npm install && npm start` (`npm start -- --locale ko` for Korean).

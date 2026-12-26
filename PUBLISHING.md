# Publishing

kiwi is released through [JitPack](https://jitpack.io), which builds a git tag on demand.

1. Set `version` in `build.gradle.kts` and add the entry to `CHANGELOG.md`.
2. Run `./gradlew build`.
3. Commit, then tag and push:

```bash
git tag v0.1.0
git push origin main v0.1.0
```

4. Open `https://jitpack.io/#KiwiWhale/kiwi`, press **Get it** on the tag and check the build log.

To try a change in another project before releasing, run `./gradlew publishToMavenLocal`.

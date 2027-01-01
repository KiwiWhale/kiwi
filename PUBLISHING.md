# Publishing to Maven Central

Every module (`kiwi-core`, `kiwi-discord`, `kiwi-test`, `kiwi-check`, `kiwi-devtools` and so on) is published under
`io.github.kiwiwhale.kiwi`. The example is not.

## Once

1. Sign in to https://central.sonatype.com with GitHub and check that the namespace `io.github.kiwiwhale` is
   verified. A GitHub sign-in only grants `io.github.<your user name>`, so the organisation namespace is added by
   hand: press **Add Namespace**, create a public repository in `KiwiWhale` named after the verification key,
   press **Verify**, then delete that repository.
2. Generate a user token on the account page.
3. Create a GPG key and publish its public part. An existing key works too.

   ```bash
   gpg --full-generate-key
   gpg --list-secret-keys --keyid-format short
   gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
   gpg --armor --export-secret-keys <KEY_ID>
   ```

4. Add these GitHub repository secrets:

   | Secret | Value |
   |---|---|
   | `MAVEN_CENTRAL_USERNAME` | token user name |
   | `MAVEN_CENTRAL_PASSWORD` | token password |
   | `SIGNING_KEY` | the whole exported private key |
   | `SIGNING_KEY_PASSWORD` | passphrase of the key |

Never commit the key or the token.

## Every release

1. Set `version` in `build.gradle.kts`, the version in the READMEs and guides, and update `CHANGELOG.md`.
2. Run `./gradlew build`, commit and push.
3. Push a tag that matches the version: `git tag v3.2.0 && git push origin v3.2.0`
4. When the `Release` workflow has finished, open the deployment on the Central Portal and press **Publish**.

A published version cannot be changed or deleted.

## Trying a change locally

`./gradlew publishToMavenLocal` needs no key. Add `mavenLocal()` to the repositories of the other project.

Releasing from your own machine works with the same four values in `~/.gradle/gradle.properties`
(`mavenCentralUsername`, `mavenCentralPassword`, `signingInMemoryKey`, `signingInMemoryKeyPassword`) and
`./gradlew publishToMavenCentral` on JDK 22 or newer.

## IntelliJ plugin

It has its own version in `kiwi-intellij/build.gradle.kts`.

1. `cd kiwi-intellij && ./gradlew buildPlugin verifyPlugin`
2. It is listed at https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework.
3. For a new version: `PUBLISH_TOKEN=... ./gradlew publishPlugin`. Keep the token and the signing key out of the repository.

Release kiwi first: the bot that New Kiwi Bot writes needs that version on Maven Central.

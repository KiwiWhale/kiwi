# Publishing to Maven Central

`kiwi-core`, `kiwi-discord`, `kiwi-data`, `kiwi-exposed`, `kiwi-test` and `kiwi-voice` are published under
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
3. Push a tag that matches the version: `git tag v2.1.0 && git push origin v2.1.0`
4. When the `Release` workflow has finished, open the deployment on the Central Portal and press **Publish**.

A published version cannot be changed or deleted.

## Trying a change locally

`./gradlew publishToMavenLocal` needs no key. Add `mavenLocal()` to the repositories of the other project.

Releasing from your own machine works with the same four values in `~/.gradle/gradle.properties`
(`mavenCentralUsername`, `mavenCentralPassword`, `signingInMemoryKey`, `signingInMemoryKeyPassword`) and
`./gradlew publishToMavenCentral` on JDK 22 or newer.

# Release

How a version reaches Maven Central (`com.tenavu:tenavu-errors-connector`). It is the flow of
`tenavu-logger`, explained step by step in
[its release.md](https://github.com/tenavu/tenavu-logger/blob/main/docs/release.md): release-please keeps
the release pull request, its merge makes the tag `vX.Y.Z`, and the tag starts `release.yml`, which
publishes after the reviewer of the environment `maven-central` approves.

A version on Maven Central cannot be removed or replaced. A mistake is fixed by a new version.

Nothing here publishes by itself: both workflows are off until the repository variables below are `true`.

## One-time setup (owner)

The namespace, the signing key and the four secrets of `maven-central` are the ones the SNAPSHOT already
uses ([snapshot.md](snapshot.md)). What is missing for a release:

1. A release App with Contents, Pull requests and Issues read and write, installed on this repository.
2. The environment `release-please`, with the variable `RELEASE_APP_CLIENT_ID` and the secret
   `RELEASE_APP_PRIVATE_KEY` of that App.
3. The ruleset `tags: v*`: only that App creates the tags, and nobody moves or deletes one.
4. The tag policy of `maven-central`:
   `gh api -X POST repos/tenavu/tenavu-errors/environments/maven-central/deployment-branch-policies -f name='v*' -f type=tag`
5. The switches, last:

   ```bash
   gh variable set RELEASE_PLEASE_ENABLED --body true -R tenavu/tenavu-errors
   gh variable set MAVEN_CENTRAL_PUBLISH --body true -R tenavu/tenavu-errors
   ```

   The first alone opens the release pull request, to read, and publishes nothing.

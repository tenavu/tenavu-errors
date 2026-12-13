# Release

How a version reaches Maven Central (`com.tenavu:tenavu-errors-connector`). It is the flow of
`tenavu-logger`, explained step by step in
[its release.md](https://github.com/tenavu/tenavu-logger/blob/main/docs/release.md): release-please keeps
the release pull request, its merge makes the tag `vX.Y.Z`, and the tag starts `release.yml`, which
uploads after the reviewer of the environment `maven-central` approves. The version stops in the Central
Portal, already validated: the owner opens
[Deployments](https://central.sonatype.com/publishing/deployments), looks at the files and presses Publish, or Drop.

A version on Maven Central cannot be removed or replaced. A mistake is fixed by a new version.

By then the tag and the GitHub release exist. After a Drop, running the workflow again uploads the same
commit; a fix in the code needs a new version, because the tag does not move. So look at the local build
before merging the release pull request.

Nothing here publishes by itself: both workflows are off until the repository variables below are `true`.

## One-time setup (owner)

The namespace, the signing key and the four secrets of `maven-central` are the ones the SNAPSHOT already
uses ([snapshot.md](snapshot.md)). What is missing for a release:

1. The release App of the family, `tenavu-logger-release`, installed on this repository too.
2. The ruleset `tags: v*` exists and lets nobody create a tag: add the App to its bypass list, so that
   only the App creates one.
3. The environment `release-please`, with the variable `RELEASE_APP_CLIENT_ID` and the secret
   `RELEASE_APP_PRIVATE_KEY` of that App, and a branch policy for `main` only: a workflow of another
   branch must not read the key.
4. The tag policy of `maven-central`:
   `gh api -X POST repos/tenavu/tenavu-errors/environments/maven-central/deployment-branch-policies -f name='v*' -f type=tag`
5. The switches, last:

   ```bash
   gh variable set RELEASE_PLEASE_ENABLED --body true -R tenavu/tenavu-errors
   gh variable set MAVEN_CENTRAL_PUBLISH --body true -R tenavu/tenavu-errors
   ```

   The first alone is safe to turn on: at the next push to `main` it opens the release
   pull request, to read, and publishes nothing. Setting the variable starts no run.

Do not merge the release pull request before every step above is done and `MAVEN_CENTRAL_PUBLISH` is
`true`: the merge makes the tag, which nobody can move, and GitHub would announce a version that Maven
Central does not have.

# Publishing the SNAPSHOT

`snapshot.yml` publishes the SNAPSHOT of `main` (`com.tenavu:tenavu-errors-connector`) to the Central Portal's snapshot
repository (`https://central.sonatype.com/repository/maven-snapshots/`), by hand. It is not Maven
Central itself: the next SNAPSHOT replaces it and nobody can rely on an old one. It exists so that
`tenavu-examples` (the example application) and `tenavu-tests` (with the three-layer example) resolve the connector the way they will resolve the release.
Nothing publishes by itself: the workflow does nothing until `MAVEN_SNAPSHOT_PUBLISH` is `true`.

Setup, once, by the repository owner (the same as `tenavu-logger`'s, steps 6 and 7 of its docs/release.md,
without the tag policy: no release workflow exists here yet):

1. The namespace `com.tenavu` has SNAPSHOTs enabled in the Portal (done once for the namespace).
2. Create the environment `maven-central` with a reviewer (the one who approves each run), a branch
   policy for `main` only, and its four secrets, read from the vault so that none is typed or printed:

   ```bash
   gh api -X PUT repos/tenavu/tenavu-errors/environments/maven-central \
     -F 'reviewers[][type]=User' -F 'reviewers[][id]=<owner user id>' \
     -F 'deployment_branch_policy[protected_branches]=false' -F 'deployment_branch_policy[custom_branch_policies]=true'
   gh api -X POST repos/tenavu/tenavu-errors/environments/maven-central/deployment-branch-policies -f name=main -f type=branch
   # CENTRAL_USERNAME, CENTRAL_PASSWORD, GPG_PRIVATE_KEY and GPG_PASSPHRASE, one command for each,
   # from the items of the vault (`set -o pipefail` stops an empty secret when `op read` fails):
   set -o pipefail; op read '<the item and field>' | gh secret set <NAME> --env maven-central -R tenavu/tenavu-errors
   ```

3. `gh variable set MAVEN_SNAPSHOT_PUBLISH --body true -R tenavu/tenavu-errors`.
4. Run the workflow (Actions, snapshot, Run workflow on `main`) and approve the environment.
5. Resolve it from another project with the repository declared for snapshots only:

```xml
<repository>
  <id>central-snapshots</id>
  <url>https://central.sonatype.com/repository/maven-snapshots/</url>
  <releases><enabled>false</enabled></releases>
  <snapshots><enabled>true</enabled></snapshots>
</repository>
```

Run it again after each merge that a consumer needs.

Locally, nothing needs a credential: `mvn clean verify -Prelease -Dgpg.skip -DskipTests` builds the
files the Portal asks for (jar, `mule-plugin` jar, sources, javadoc, pom) in `target/`. Do not run
`deploy` locally.

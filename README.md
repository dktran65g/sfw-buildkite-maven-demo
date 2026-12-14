# sfw-buildkite-maven-demo

Small Java 21 HTTP service (JDK HttpServer + Gson, JUnit 5 tests) used to show Buildkite CI fetching
Maven dependencies and plugins through the [Socket Firewall](https://docs.socket.dev) running on AWS
ECS Fargate in a private CI VPC.

## Endpoints

| Path | Response |
|---|---|
| `/health` | `{"status":"ok"}` |
| `/id` | a new UUID |
| `/stats?n=3,1,2` | `{"count":3,"sum":6.0,"mean":2.0,"sorted":[1.0,2.0,3.0]}` |

## Branches

| Branch | What happens on Buildkite |
|---|---|
| `main` | every plugin and dependency comes through the Socket Firewall, then the 8 tests pass |
| `demo/blocked-dependency` | adds `org.jspecify:jspecify:0.3.0`. The demo org's policy blocks every 0.x version, so the firewall returns 403 for the jar (`Blocked by Socket Security Policy`) and Maven stops |

JSpecify is annotations only with no dependencies, so nothing risky could reach the agent even if the
block were turned off. Version 1.0.0 is allowed.

## How the build proves the firewall path

- `.buildkite/settings.xml` mirrors every repository (`mirrorOf *`) to `${env.MAVEN_MIRROR_URL}`,
  which the agent boot script sets to `https://socket-firewall.ci.internal/maven` (the firewall's route
  to Maven Central). Plugins and dependencies both go through it.
- Java ignores `SSL_CERT_FILE`, so `.buildkite/ci.sh` copies the JDK truststore and adds the demo CA
  from the read-only `/etc/socket-firewall` mount.
- `ci.sh` runs `mvn test` and fails if any artifact came from a repository other than the firewall,
  or if nothing came through it. A blocked artifact shows up as an HTTP 403 from the firewall.

Plugin versions are pinned in `pom.xml` so every build fetches the same artifacts. The pipeline
targets `queue: default` and `stack: socket-firewall-demo-buildkite`, so it only runs on agents
inside the CI VPC.

## Socket policy note

The demo org's policy blocks every 0.x version (rule "Alerts in version 0.*"). The only 0.x artifacts
this build needed came from `maven-resources-plugin` 3.5.0:

```
maven-resources-plugin 3.5.0 -> maven-filtering 3.5.0 -> org.codehaus.plexus:plexus-build-api 1.2.0
  -> org.sonatype.plexus:plexus-build-api 0.0.7          (blocked)
  -> org.eclipse.sisu:org.eclipse.sisu.plexus 0.9.0.M4   (blocked)
```

Every release of the resources plugin depends on some 0.x `plexus-build-api`, and excluding the two
artifacts breaks the plugin (Guice cannot inject `MavenResourcesFiltering`). This project has no
`src/main/resources` or `src/test/resources`, so `pom.xml` unbinds the two default resources
executions (`<phase>none</phase>`). Maven then never resolves that plugin's dependencies, and the
compiler and surefire plugins need nothing from the 0.x range.

If you add resource files, restore those executions and either allow the two artifacts in the
Socket policy or narrow the 0.x rule.

Verified in `maven:3.9-eclipse-temurin-21` through the firewall: `BUILD SUCCESS`, 8 tests, 118
artifacts via Socket Firewall, 0 from any other repository.

## Run locally

```bash
mvn test
mvn -q compile exec:java -Dexec.mainClass=io.github.dktran65g.sfwdemo.App   # http://localhost:8080/stats?n=3,1,2
```

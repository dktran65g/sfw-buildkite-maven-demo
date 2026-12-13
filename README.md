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

Maven's plugin runtime depends on Eclipse Sisu (`org.eclipse.sisu.*` 0.9.x) and on
`org.sonatype.plexus:plexus-build-api` 0.0.7. A Socket policy rule that blocks every 0.x version
will block those artifacts and fail the build.

## Run locally

```bash
mvn test
mvn -q compile exec:java -Dexec.mainClass=io.github.dktran65g.sfwdemo.App   # http://localhost:8080/stats?n=3,1,2
```

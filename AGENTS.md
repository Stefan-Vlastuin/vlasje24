# Vlasje24 agent instructions

Lees ook `CLAUDE.md` voor de projectarchitectuur, conventies en workflows.

## Backendtests in deze agentomgeving

Voer Maven hier niet rechtstreeks op de host uit. De host heeft wel een Java 21-runtime,
maar geen Java 21-compiler (`javac`). Daardoor faalt `cd backend && mvn test` met
`release version 21 not supported`.

Gebruik vanuit de repository-root de Java 21-buildcontainer:

```bash
docker run --rm \
  -v "$PWD/backend:/workspace" \
  -v "$HOME/.m2:/root/.m2" \
  -w /workspace \
  maven:3.9-eclipse-temurin-21 \
  mvn test
```

Gebruik voor repository-, migratie- en andere Testcontainers-tests ook de Docker-socket
en het hostnetwerk, zodat de tijdelijke MySQL-container bereikbaar is:

```bash
docker run --rm --network host \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -v "$PWD/backend:/workspace" \
  -v "$HOME/.m2:/root/.m2" \
  -w /workspace \
  maven:3.9-eclipse-temurin-21 \
  mvn test
```

Gerichte tests kunnen met hetzelfde commando worden uitgevoerd door bijvoorbeeld
`mvn -Dtest=AwardServiceTest,AwardControllerTest test` als laatste regel te gebruiken.

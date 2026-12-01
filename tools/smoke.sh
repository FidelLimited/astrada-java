#!/usr/bin/env bash
# After a release: resolve co.astrada:astrada-java:VERSION from Maven Central in a new, empty Maven
# project (its own local repository, so nothing built here is reused), compile a small program
# against it, and read a recorded real API response. Fails when the registry does not serve that
# version, when the resolved jar reports another version, or when the response does not read.
# Central can take a while to serve a new version: it retries for up to SMOKE_WAIT_SECONDS
# (default 1800).
#
#   bash tools/smoke.sh VERSION       from Maven Central (publish.yml runs this)
#   SMOKE_LOCAL=1 bash tools/smoke.sh 0.0.0-SNAPSHOT   the version `mvn install` put in ~/.m2, with
#                                     plugins from Central (build.yml runs this on every pull request)
#   SMOKE_OFFLINE=1 also, to run with no network once ~/.m2 has the plugins
set -euo pipefail

version="${1:?usage: tools/smoke.sh VERSION}"
here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d -t astrada-smoke.XXXXXX)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/src/main/java"
cp "$here/smoke/Smoke.java" "$work/src/main/java/Smoke.java"
cat > "$work/pom.xml" <<POM
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>smoke</groupId>
  <artifactId>smoke</artifactId>
  <version>1</version>
  <properties>
    <maven.compiler.release>11</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>
  <dependencies>
    <dependency>
      <groupId>co.astrada</groupId>
      <artifactId>astrada-java</artifactId>
      <version>${version}</version>
    </dependency>
  </dependencies>
</project>
POM

if [[ -n "${SMOKE_LOCAL:-}" ]]; then
  mvn_args=(-B -q --no-transfer-progress)
  if [[ -n "${SMOKE_OFFLINE:-}" ]]; then mvn_args+=(-o); fi
else
  mvn_args=(-B -q --no-transfer-progress -U "-Dmaven.repo.local=$work/m2")
fi

deadline=$(( $(date +%s) + ${SMOKE_WAIT_SECONDS:-1800} ))
until (cd "$work" && mvn "${mvn_args[@]}" dependency:build-classpath -Dmdep.outputFile=cp.txt compile); do
  if [[ -n "${SMOKE_LOCAL:-}" || $(date +%s) -ge $deadline ]]; then
    echo "smoke: could not resolve and compile against co.astrada:astrada-java:${version}" >&2
    exit 1
  fi
  echo "smoke: ${version} not served yet; trying again in 60 seconds"
  sleep 60
done
java -cp "$work/target/classes:$(cat "$work/cp.txt")" Smoke "$version" "$here/smoke/recorded-transaction-message.json"

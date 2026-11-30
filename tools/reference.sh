#!/usr/bin/env bash
# Builds the reference site into SITE_DIR (default: site; it must be empty or absent), the way the
# public repository's docs.yml publishes it at https://fidellimited.github.io/astrada-java/ (so
# this file is part of the public export):
#   SITE_DIR/                 the HTML Javadoc of src/main/java
#   SITE_DIR/md/reference/    the same classes and comments as markdown (tools/MarkdownDoclet.java)
#   SITE_DIR/md/guide/, SITE_DIR/llms.txt, SITE_DIR/llms-full.txt   from the README (tools/llms.mjs)
# It fails when a link in llms.txt or a markdown page points at a page or file that does not exist.
# Needs a JDK 11 or later, Maven and Node.js 20 or later.
#   tools/reference.sh [SITE_DIR]
set -euo pipefail

site="${1:-site}"
if [[ -e "$site" ]] && [[ -n "$(ls -A "$site")" ]]; then
  echo "reference: $site is not empty" >&2
  exit 1
fi
mkdir -p "$site"
site="$(cd "$site" && pwd)"
cd "$(dirname "$0")/.."
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

mvn -B -q --no-transfer-progress dependency:build-classpath -Dmdep.outputFile="$work/classpath.txt"
classpath="$(cat "$work/classpath.txt")"
# The project's own coordinates and URL, as Maven reads them (a <parent>, <scm> or <licenses> block
# cannot change them); tools/llms.mjs gets them through the environment.
pom_value() {
  mvn -B -q --no-transfer-progress org.apache.maven.plugins:maven-help-plugin:3.5.1:evaluate \
    -Dexpression="project.$1" -DforceStdout
}
LLMS_GROUP_ID="$(pom_value groupId)"
LLMS_ARTIFACT_ID="$(pom_value artifactId)"
LLMS_VERSION="$(pom_value version)"
LLMS_REPO_URL="$(pom_value url)"
export LLMS_GROUP_ID LLMS_ARTIFACT_ID LLMS_VERSION LLMS_REPO_URL
version="$LLMS_VERSION"

# The same tag and lint settings as the javadoc jar in pom.xml.
javadoc -quiet -Xdoclint:none -encoding UTF-8 -d "$site" -sourcepath src/main/java \
  -subpackages co.astrada.client -classpath "$classpath" \
  -tag 'http.response.details:a:Http Response Details:' \
  -windowtitle "Astrada Java SDK ${version}" -doctitle "Astrada Java SDK ${version}"

javac -d "$work/doclet" tools/MarkdownDoclet.java
javadoc -quiet -encoding UTF-8 -doclet MarkdownDoclet -docletpath "$work/doclet" \
  --out "$site/md/reference" -sourcepath src/main/java -subpackages co.astrada.client \
  -classpath "$classpath"

node tools/llms.mjs "$site" README.md

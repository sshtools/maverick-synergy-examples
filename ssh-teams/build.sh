#!/bin/sh
set -eu
cd "$(dirname "$0")"
revision=c0c30f0d349776c196327cdacb9f65feea803e1b
mkdir -p target
tmp=$(mktemp -d "$PWD/target/lib.XXXXXXXX")
trap 'rm -rf "$tmp"' EXIT
git clone -q https://github.com/sshtools/sshteam-lib.git "$tmp"
git -C "$tmp" checkout -q --detach "$revision"
repo="$PWD/target/m2"
mvn -B -ntp -f "$tmp/pom.xml" -Dmaven.repo.local="$repo" \
    -Dmaverick.version=3.2.1 -DskipTests install
mvn -B -ntp -nsu -Dmaven.repo.local="$repo" test-compile \
    org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath \
    -Dmdep.outputFile=target/cp

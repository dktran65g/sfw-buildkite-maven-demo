#!/bin/sh
# Fetch Maven dependencies and plugins through the Socket Firewall, prove nothing bypassed it, then test.
# Runs inside maven:3.9-eclipse-temurin-21 on a Buildkite Elastic CI Stack agent in the CI VPC.
set -eu

# Agents booted after the Maven route was added export MAVEN_MIRROR_URL; fall back to the firewall URL.
export MAVEN_MIRROR_URL="${MAVEN_MIRROR_URL:-${SOCKET_FIREWALL_URL:?SOCKET_FIREWALL_URL is not set on this agent}/maven}"

echo "--- :socket: Maven mirror"
echo "MAVEN_MIRROR_URL=${MAVEN_MIRROR_URL}"

# Java ignores SSL_CERT_FILE: add the demo CA to a copy of the JDK truststore.
CA=/etc/socket-firewall/ca.pem
if [ -f "$CA" ]; then
  cp "$JAVA_HOME/lib/security/cacerts" /tmp/truststore.jks
  keytool -importcert -noprompt -alias socket-firewall-ci-ca -file "$CA" \
    -keystore /tmp/truststore.jks -storepass changeit > /dev/null
  export MAVEN_OPTS="${MAVEN_OPTS:-} -Djavax.net.ssl.trustStore=/tmp/truststore.jks -Djavax.net.ssl.trustStorePassword=changeit"
  echo "Added the demo CA to /tmp/truststore.jks"
fi

echo "--- :maven: mvn test"
rc=0
mvn -B -s .buildkite/settings.xml test > mvn.log 2>&1 || rc=$?
grep -vE "^\[INFO\] Download(ing|ed) from " mvn.log

via_firewall=$(grep -cE "Downloaded from [^:]+: https://socket-firewall\.ci\.internal/maven/" mvn.log || true)
direct=$(grep -E "Download(ing|ed) from [^:]+: https://" mvn.log | grep -vc "https://socket-firewall\.ci\.internal/maven/" || true)
echo "Artifacts downloaded via Socket Firewall: ${via_firewall}; requests to any other repository: ${direct}"

if [ "$rc" -ne 0 ]; then
  if grep -qE "status code: 403|403 Forbidden|[Bb]locked" mvn.log; then
    echo "^^^ +++"
    echo ":no_entry: Socket Firewall blocked a Maven artifact:"
    grep -E "status code: 403|403 Forbidden|[Bb]locked" mvn.log | head -5
  fi
  exit "$rc"
fi
if [ "$direct" -ne 0 ] || [ "$via_firewall" -eq 0 ]; then
  echo "^^^ +++"
  echo ":warning: some Maven artifacts did not go through the Socket Firewall"
  exit 1
fi

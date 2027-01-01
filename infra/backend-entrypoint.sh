#!/usr/bin/env bash
set -euo pipefail
if [ -f /certs/ca.crt ]; then
  keytool -delete -alias narrekappe-ca -keystore "$JAVA_HOME/lib/security/cacerts" -storepass changeit >/dev/null 2>&1 || true
  keytool -importcert -noprompt -trustcacerts -alias narrekappe-ca \
    -file /certs/ca.crt -keystore "$JAVA_HOME/lib/security/cacerts" -storepass changeit
fi
exec java -jar /app/app.jar

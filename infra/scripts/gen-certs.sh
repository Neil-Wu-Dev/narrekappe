#!/usr/bin/env bash
set -euo pipefail
mkdir -p certs
cd certs
openssl req -x509 -newkey rsa:2048 -nodes -days 365 \
  -keyout ca.key -out ca.crt -subj "/CN=Narrekappe-Internal-CA"
cat <<'SAN' > san.ext
subjectAltName=DNS:orchestrator,DNS:services,DNS:localhost,IP:10.10.1.10,IP:192.168.211.38,IP:192.168.211.105,IP:127.0.0.1
extendedKeyUsage=serverAuth
SAN
openssl req -newkey rsa:2048 -nodes -keyout server.key -out server.csr -subj "/CN=narrekappe"
openssl x509 -req -in server.csr -CA ca.crt -CAkey ca.key -CAcreateserial -out server.crt -days 365 -extfile san.ext
chmod 644 ca.crt server.crt server.key
echo "Generated internal TLS certificates in infra/certs/"

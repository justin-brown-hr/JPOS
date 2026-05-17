#!/bin/bash
# ============================================================
# jPOS Switch Startup Script
# ============================================================

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_DIR="$(dirname "$SCRIPT_DIR")"
PROJECT_DIR="$(dirname "$DEPLOY_DIR")"

# Java options - tune for production
JAVA_OPTS="-Xms256m -Xmx512m"
JAVA_OPTS="$JAVA_OPTS -Djava.security.egd=file:/dev/./urandom"
JAVA_OPTS="$JAVA_OPTS -Dlogback.configurationFile=$DEPLOY_DIR/cfg/logback.xml"

echo "Starting jPOS Switch..."
echo "Deploy dir: $DEPLOY_DIR"

cd "$DEPLOY_DIR"

java $JAVA_OPTS \
  -cp "lib/*" \
  org.jpos.q2.Q2 \
  --deploydir cfg

echo "jPOS Switch stopped."

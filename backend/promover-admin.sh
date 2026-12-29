#!/bin/sh
#
# Promove um usuario existente para o papel global SYSADMIN.
#
# Uso:
#   ./promover-admin.sh <email>
#
# O script empacota a aplicacao (caso ainda nao exista JAR) e executa o runner
# CLI --promote-admin=<email> sem subir o servidor web, evitando conflito de
# porta com uma eventual API ja em execucao.
#
# Códigos de saída:
#   0 - papel concedido ou ja possuído pelo usuario
#   1 - e-mail ausente/invalido ou usuario nao encontrado
set -e

EMAIL="$1"

if [ -z "$EMAIL" ]; then
  echo "Uso: $0 <email>" >&2
  exit 1
fi

cd "$(dirname "$0")"

JAR="$(ls target/scheduler-*.jar 2>/dev/null | head -n 1 || true)"

if [ -z "$JAR" ]; then
  echo "[promover-admin] Nenhum JAR encontrado em target/; executando o build..." >&2
  ./mvnw -q clean package -DskipTests
  JAR="$(ls target/scheduler-*.jar 2>/dev/null | head -n 1)"
fi

if [ -z "$JAR" ]; then
  echo "[promover-admin] Falha ao localizar o JAR gerado." >&2
  exit 1
fi

exec java -jar "$JAR" \
  --spring.main.web-application-type=none \
  --promote-admin="$EMAIL"

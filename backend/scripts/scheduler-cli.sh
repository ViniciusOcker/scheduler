#!/bin/sh
#
# scheduler-cli - wrapper da CLI administrativa do Scheduler.
#
# Uso:
#   ./scripts/scheduler-cli.sh -h | --help
#   ./scripts/scheduler-cli.sh --promote-admin=<email>
#   ./scripts/scheduler-cli.sh --demote-admin=<email>     (alias: --remove-admin=<email>)
#
# Dentro do contêiner `back` da stack infra-stab:
#   docker compose -f infra/infra-stab/docker-compose.yml exec back \
#     /app/scheduler-cli.sh --promote-admin=<email>
#
# Os comandos administrativos NÃO iniciam o servidor web: a própria aplicação detecta as
# opções CLI e sobe o contexto Spring com WebApplicationType.NONE (porta 8080 livre).
# Sem opções administrativas, o wrapper inicia a API normalmente (use com moderação).
#
# Localmente, caso não exista JAR em backend/target/, a aplicação é empacotada
# (pulando testes) antes de executar.
#
# Códigos de saída:
#   0 - ação concluída (ou o usuário já estava no estado desejado / ajuda exibida)
#   1 - usuário não encontrado, e-mail ausente/inválido, comandos conflitantes
#       ou falha de inicialização
set -e

AQUI="$(cd "$(dirname "$0")" && pwd)"
RAIZ="$(dirname "$AQUI")"

# Contêiner: o script fica em /app ao lado de app.jar.
# Desenvolvimento local: o JAR fica em <raiz>/target/scheduler-*.jar.
if [ -f "$AQUI/app.jar" ]; then
  JAR="$AQUI/app.jar"
else
  JAR="$(ls "$RAIZ"/target/scheduler-*.jar 2>/dev/null | head -n 1 || true)"
  if [ -z "$JAR" ]; then
    echo "[scheduler-cli] Nenhum JAR encontrado; executando o build..." >&2
    (cd "$RAIZ" && ./mvnw -q clean package -DskipTests)
    JAR="$(ls "$RAIZ"/target/scheduler-*.jar 2>/dev/null | head -n 1 || true)"
  fi
  if [ -z "$JAR" ]; then
    echo "[scheduler-cli] Falha ao localizar o JAR gerado." >&2
    exit 1
  fi
fi

exec java -jar "$JAR" "$@"
#!/usr/bin/env bash
# Testa as salvaguardas dos serviços de restauração do docker-compose.yml contra erros de operador,
# usando volumes Docker descartáveis (nada de produção é tocado). Uso: scripts/testar-restore-anexos.sh
#   1. restore-anexos com o dump do BANCO        -> recusa, anexos intactos
#   2. restore-anexos com um .tar.gz corrompido  -> recusa, anexos intactos
#   3. restore-anexos com o arquivo certo        -> anexos restaurados
#   4. restore (banco) com o arquivo de ANEXOS   -> recusa antes do dropdb
set -uo pipefail
cd "$(dirname "$0")/.."

export IO_PROJECT="sgltest$$" IO_APP=api IO_STAGE=release
export DB_USER=x DB_PASSWD=y SGL_JWT_SECRET=z SGL_CORPORATE_USERNAME=u SGL_CORPORATE_PASSWORD=p
ANEXOS="${IO_PROJECT}_api_release_anexos"; BACKUP="${IO_PROJECT}_api_release_backup"
falhas=0
ok()    { echo "OK   $1"; }
falha() { echo "FALHA $1"; falhas=$((falhas + 1)); }
limpar() { docker volume rm -f "$ANEXOS" "$BACKUP" >/dev/null 2>&1; }
trap limpar EXIT

docker volume create "$ANEXOS" >/dev/null && docker volume create "$BACKUP" >/dev/null
# Um anexo "atual" e, no backup, um dump de banco, um tar de anexos e um tar corrompido.
docker run --rm -v "$ANEXOS":/anexos -v "$BACKUP":/backup alpine:3 sh -c '
  mkdir -p /anexos/2026/12 && echo atual > /anexos/2026/12/atual.pdf &&
  mkdir -p /tmp/a/2026/11 && echo antigo > /tmp/a/2026/11/antigo.pdf &&
  tar -czf /backup/2026_12_01_sgl_api_release_1.sql_anexos.tar.gz -C /tmp/a . &&
  echo "select 1;" > /tmp/d.sql && tar -czf /backup/2026_12_01_sgl_api_release_1.sql.tar.gz -C /tmp d.sql &&
  head -c 100 /backup/2026_12_01_sgl_api_release_1.sql_anexos.tar.gz > /backup/2026_12_02_corrompido_anexos.tar.gz'
anexo_atual_existe() { docker run --rm -v "$ANEXOS":/anexos alpine:3 test -f /anexos/2026/12/atual.pdf; }
restaurar_anexos() { BACKUP_FILE_TO_RESTORE="$1" docker compose --profile cli run --rm --no-deps restore-anexos >/dev/null 2>&1; }

if restaurar_anexos 2026_12_01_sgl_api_release_1.sql.tar.gz; then falha "1: aceitou o dump do banco"; else ok "1: recusou o dump do banco"; fi
anexo_atual_existe && ok "1: anexos intactos" || falha "1: anexos apagados"

if restaurar_anexos 2026_12_02_corrompido_anexos.tar.gz; then falha "2: aceitou tar corrompido"; else ok "2: recusou tar corrompido"; fi
anexo_atual_existe && ok "2: anexos intactos" || falha "2: anexos apagados"

if restaurar_anexos 2026_12_01_sgl_api_release_1.sql_anexos.tar.gz; then ok "3: restaurou"; else falha "3: não restaurou"; fi
docker run --rm -v "$ANEXOS":/anexos alpine:3 test -f /anexos/2026/11/antigo.pdf && ok "3: arquivo do backup presente" || falha "3: arquivo do backup ausente"

# O serviço "restore" precisa da rede do banco; aqui o mesmo comando roda num container avulso,
# com o volume de backup, só para ver se ele para antes de apagar o banco (dropdb).
cmd=$(BACKUP_FILE_TO_RESTORE=2026_12_01_sgl_api_release_1.sql_anexos.tar.gz docker compose --profile cli config --format json \
  | python3 -I -c 'import json,sys; print(json.load(sys.stdin)["services"]["restore"]["command"][-1].replace("$$", "$"))')
saida=$(docker run --rm -v "$BACKUP":/backup postgres:16-alpine sh -c "$cmd" 2>&1)
if echo "$saida" | grep -q 'dropdb'; then falha "4: chegou ao dropdb com o arquivo de anexos"; else ok "4: parou antes do dropdb"; fi

echo "falhas: $falhas"; exit "$falhas"

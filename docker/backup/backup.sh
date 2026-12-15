#!/usr/bin/env bash
# PetSpot 운영 서버 매일 백업 (cron 04:00, docs/5-operations/RUNBOOK.md 5장)
#   DB(pg_dump -Fc) + 리뷰 사진 볼륨 → ~/backups (7일 보관) + OCI Object Storage(petspot-backups 버킷)
#   Object Storage 업로드는 .env의 BACKUP_PAR_URL(쓰기 전용 사전 인증 URL)이 있을 때만 한다.
set -euo pipefail
cd "$(dirname "$0")/../.."

env_value() { grep -E "^$1=" .env | tail -1 | cut -d= -f2-; }
DB_USER="$(env_value DB_USERNAME)"; DB_USER="${DB_USER:-petspot}"
PAR_URL="$(env_value BACKUP_PAR_URL)"

DIR="$HOME/backups"; mkdir -p "$DIR"
TS="$(date +%Y%m%d-%H%M)"
DB_FILE="$DIR/petspot-db-$TS.dump"
UP_FILE="$DIR/petspot-uploads-$TS.tgz"

docker exec petspot-db pg_dump -U "$DB_USER" -d petspot_db -Fc > "$DB_FILE"
docker run --rm -v petspot_review_uploads:/u:ro alpine tar czf - --numeric-owner -C /u . > "$UP_FILE"

uploaded="local only"
if [ -n "$PAR_URL" ]; then
  for f in "$DB_FILE" "$UP_FILE"; do
    curl -fsS --retry 3 -X PUT --upload-file "$f" "${PAR_URL}$(basename "$f")" > /dev/null
  done
  uploaded="uploaded"
fi

find "$DIR" -maxdepth 1 -name 'petspot-*' -mtime +6 -delete
echo "$(date '+%F %T') backup ok: db $(du -h "$DB_FILE" | cut -f1), uploads $(du -h "$UP_FILE" | cut -f1), $uploaded"

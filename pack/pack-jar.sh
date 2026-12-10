#!/usr/bin/env bash
# 1/3  fat JAR：对方机器需要 Java 17+
# 用法：./pack/pack-jar.sh
# 产物：dist/Textsend_<版本>.jar
set -euo pipefail
# shellcheck source=common.sh
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/common.sh"

need mvn
mkdir -p "$DIST"

if [[ "${SKIP_JAR:-}" == 1 && -f "$FAT_JAR" ]]; then
  echo "跳过 Maven（已有 $FAT_JAR）"
  exit 0
fi

echo "==> Maven shade"
# 四个平台同时打时，Maven Central 常回 429。先错开几秒，失败再退避重试。
if [[ -n "${GITHUB_ACTIONS:-}" ]]; then
  jitter=$((RANDOM % 25))
  echo "CI 上先等 ${jitter}s，错开各平台同时下载"
  sleep "$jitter"
fi
attempt=1
max=6
wait=20
while true; do
  if mvn -q -DskipTests package; then
    break
  fi
  if (( attempt >= max )); then
    echo "Maven 连续失败 ${max} 次。若日志是 HTTP 429，是中央仓库限流，过一会儿重跑这次 Action。" >&2
    exit 1
  fi
  echo "Maven 失败（第 ${attempt}/${max} 次），${wait}s 后重试…" >&2
  sleep "$wait"
  attempt=$((attempt + 1))
  if (( wait < 120 )); then
    wait=$((wait * 2))
  fi
done

if [[ ! -f "$ROOT/target/TextSend.jar" ]]; then
  echo "Maven 没有打出 target/TextSend.jar" >&2
  exit 1
fi
cp -f "$ROOT/target/TextSend.jar" "$FAT_JAR"
rm -f "$DIST/TextSend.jar"
echo "OK  $FAT_JAR"
echo "运行：java -jar \"$FAT_JAR\""
echo "配置文件会写在 jar 同一目录的 textsend.properties"

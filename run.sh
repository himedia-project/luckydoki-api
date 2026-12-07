#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

ENV_MODE="dev"
ACTION="up"
BUILD_FLAG=false
INIT_DB=false
INIT_IMAGES=false
AUTO_YES=false
TIMEOUT_SEC=300

usage() {
  cat <<'EOF'
사용법: ./run.sh [옵션]

옵션:
  --dev              개발 환경 사용 (기본값, docker-compose.dev.yml)
  --prod             운영 환경 사용 (docker-compose.prod.yml)
  --build, -b        spring-app-api 이미지를 다시 빌드 후 실행
  --init-db          (dev 전용) DB 초기화(create + data.sql) + 상품 이미지 MinIO 시딩 후
                     자동으로 안전 모드(update + never)로 복귀 및 검증
  --init-images      (dev 전용) 기존 DB 유지 상태에서 초기 더미 이미지를 MinIO에 시딩
  -y, --yes          --init-db 실행 시 확인 프롬프트 생략
  --down             컨테이너 중지 및 제거 (docker compose down)
  --logs             spring_app_api 실시간 로그 보기
  --status           컨테이너 상태 확인 (docker compose ps)
  -h, --help         도움말 출력

예시:
  ./run.sh                    # dev 환경 일반 실행 (안전 모드: update/never)
  ./run.sh --build            # dev 환경 이미지 재빌드 후 실행
  ./run.sh --init-db          # dev DB 초기화(data.sql + NotProd + MinIO 이미지 + ES)
  ./run.sh --init-db --build  # 이미지 재빌드 + DB 초기화 + MinIO 이미지 시딩
  ./run.sh --init-images      # 기존 DB 유지 + 초기 더미 이미지만 MinIO에 보충 업로드
  ./run.sh --prod --build     # prod 환경 실행
  ./run.sh --down             # dev 컨테이너 종료
  ./run.sh --logs             # spring_app_api 로그 확인
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dev)
      ENV_MODE="dev"
      shift
      ;;
    --prod)
      ENV_MODE="prod"
      shift
      ;;
    --build|-b)
      BUILD_FLAG=true
      shift
      ;;
    --init-db)
      INIT_DB=true
      shift
      ;;
    --init-images)
      INIT_IMAGES=true
      shift
      ;;
    -y|--yes)
      AUTO_YES=true
      shift
      ;;
    --down)
      ACTION="down"
      shift
      ;;
    --logs)
      ACTION="logs"
      shift
      ;;
    --status)
      ACTION="status"
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "[오류] 알 수 없는 옵션: $1"
      echo ""
      usage
      exit 1
      ;;
  esac
done

COMPOSE_FILE="docker-compose.${ENV_MODE}.yml"

if [[ ! -f "$COMPOSE_FILE" ]]; then
  echo "[오류] $COMPOSE_FILE 파일을 찾을 수 없습니다."
  exit 1
fi

if [[ ! -f ".env" ]]; then
  echo "[오류] .env 파일이 없습니다. 먼저 .env 파일을 생성해 주세요."
  exit 1
fi

# .env에서 특정 키 읽기 (Windows CRLF 안전 처리)
get_env_val() {
  local key="$1"
  local line
  line=$(grep -E "^${key}=" .env | tail -n 1 | tr -d '\r' || true)
  echo "${line#*=}"
}

wait_for_spring_log() {
  local pattern="$1"
  local label="$2"
  local elapsed=0

  echo ">>> [${label}] 완료 대기 중... (최대 ${TIMEOUT_SEC}초)"
  while (( elapsed < TIMEOUT_SEC )); do
    local state
    state=$(docker inspect -f '{{.State.Status}}' spring_app_api 2>/dev/null || echo "missing")
    if [[ "$state" == "exited" || "$state" == "restarting" || "$state" == "dead" ]]; then
      echo ""
      echo "[오류] spring_app_api 컨테이너가 비정상 종료되었습니다 (상태: ${state}). 최근 로그:"
      docker logs --tail 40 spring_app_api || true
      exit 1
    fi

    if docker logs spring_app_api 2>&1 | grep -F "$pattern" >/dev/null; then
      echo ">>> [${label}] 완료! (${elapsed}초)"
      return 0
    fi

    if (( elapsed > 0 && elapsed % 9 == 0 )); then
      echo "    ... 진행 중 (${elapsed}초 경과)"
    fi

    sleep 3
    elapsed=$((elapsed + 3))
  done

  echo "[오류] ${TIMEOUT_SEC}초 내에 [${label}] 로그를 확인하지 못했습니다. 최근 로그:"
  docker logs --tail 40 spring_app_api || true
  exit 1
}

case "$ACTION" in
  down)
    echo ">>> [${ENV_MODE}] 컨테이너 종료 중..."
    docker compose -f "$COMPOSE_FILE" down
    exit 0
    ;;
  logs)
    docker logs -f spring_app_api
    exit 0
    ;;
  status)
    docker compose -f "$COMPOSE_FILE" ps
    exit 0
    ;;
esac

print_minio_summary() {
  local minio_user minio_pass minio_bucket
  minio_user=$(get_env_val "MINIO_ROOT_USER")
  minio_pass=$(get_env_val "MINIO_ROOT_PASSWORD")
  minio_bucket=$(get_env_val "MINIO_BUCKET_NAME")

  echo -n "MinIO 버킷 오브젝트 수 (${minio_bucket}): "
  docker exec minio sh -c "mc alias set local http://localhost:9000 \"${minio_user}\" \"${minio_pass}\" >/dev/null 2>&1 && mc ls \"local/${minio_bucket}\" | wc -l" 2>/dev/null || echo "조회 실패"
}

if [[ "$INIT_DB" == true ]]; then
  if [[ "$ENV_MODE" == "prod" ]]; then
    echo "[차단] 운영 환경(--prod)에서는 --init-db 옵션을 사용할 수 없습니다."
    exit 1
  fi

  if [[ "$AUTO_YES" == false ]]; then
    echo "[주의] dev MySQL(luckydoki)의 기존 테이블/데이터가 삭제되고 data.sql + MinIO 상품 이미지가 적재됩니다."
    read -r -p "계속 진행할까요? (y/N): " answer
    if [[ ! "$answer" =~ ^[Yy]$ ]]; then
      echo "취소되었습니다."
      exit 0
    fi
  fi

  if [[ "$BUILD_FLAG" == true ]]; then
    echo ">>> [1/4] spring-app-api 이미지 빌드 중..."
    docker compose -f "$COMPOSE_FILE" build spring-app-api
  fi

  echo ">>> [2/4] 인프라 기동 및 DB 초기화 + MinIO 상품 이미지 시딩 실행 중..."
  # 인프라 서비스 먼저 기동 (spring-app-api 제외)
  docker compose -f "$COMPOSE_FILE" up -d db mongodb redis elasticsearch kafka minio minio-init logstash kibana

  # spring-app-api만 초기화 모드(create + always + seed-images)로 재생성
  docker compose -f "$COMPOSE_FILE" rm -sf spring-app-api
  DEV_DDL_AUTO=create DEV_SQL_INIT_MODE=always DEV_SEED_IMAGES=true \
    docker compose -f "$COMPOSE_FILE" up -d spring-app-api

  wait_for_spring_log "Welcome Coupon, Member, Shop" "1-1단계: data.sql + NotProd 초기화"
  wait_for_spring_log "MinIO dummy image seeding completed" "1-2단계: 초기 더미 이미지 MinIO 시딩"

  echo ">>> [3/4] 안전 모드(update + never)로 자동 복귀 및 Elasticsearch 색인 중..."
  docker compose -f "$COMPOSE_FILE" rm -sf spring-app-api
  DEV_DDL_AUTO=update DEV_SQL_INIT_MODE=never DEV_SEED_IMAGES=false \
    docker compose -f "$COMPOSE_FILE" up -d spring-app-api

  wait_for_spring_log "Started LuckydokiApiApplication" "2단계: 안전 모드 기동 & ES 색인"

  echo ">>> [4/4] 초기화 결과 요약"
  MYSQL_USER_VAL=$(get_env_val "MYSQL_USER")
  MYSQL_PASS_VAL=$(get_env_val "MYSQL_PASSWORD")
  MYSQL_DB_VAL=$(get_env_val "MYSQL_DATABASE")

  docker exec -e MYSQL_PWD="$MYSQL_PASS_VAL" mysql_db mysql -u "$MYSQL_USER_VAL" "$MYSQL_DB_VAL" -e \
    "SELECT 'category' AS table_name, COUNT(*) AS row_count FROM category
     UNION ALL SELECT 'tag', COUNT(*) FROM tag
     UNION ALL SELECT 'product', COUNT(*) FROM product
     UNION ALL SELECT 'product_image_list', COUNT(*) FROM product_image_list
     UNION ALL SELECT 'review', COUNT(*) FROM review
     UNION ALL SELECT 'event', COUNT(*) FROM event
     UNION ALL SELECT 'community', COUNT(*) FROM community
     UNION ALL SELECT 'community_image_list', COUNT(*) FROM community_image_list
     UNION ALL SELECT 'comment', COUNT(*) FROM comment
     UNION ALL SELECT 'member', COUNT(*) FROM member
     UNION ALL SELECT 'shop', COUNT(*) FROM shop
     UNION ALL SELECT 'coupon', COUNT(*) FROM coupon;" 2>/dev/null || true

  echo ""
  echo "Elasticsearch 인덱스 건수:"
  echo -n "  - products:    "
  curl -sf http://localhost:9200/products/_count || echo "조회 실패"
  echo ""
  echo -n "  - communities: "
  curl -sf http://localhost:9200/communities/_count || echo "조회 실패"
  echo ""
  echo ""
  print_minio_summary
  echo ""
  echo ">>> DB 초기화, MinIO 이미지 시딩 및 안전 모드 전환이 완료되었습니다! (http://localhost:8080/swagger-ui/index.html)"
  exit 0
fi

if [[ "$INIT_IMAGES" == true ]]; then
  if [[ "$ENV_MODE" == "prod" ]]; then
    echo "[차단] 운영 환경(--prod)에서는 --init-images 옵션을 사용할 수 없습니다."
    exit 1
  fi

  if [[ "$BUILD_FLAG" == true ]]; then
    echo ">>> [1/3] spring-app-api 이미지 빌드 중..."
    docker compose -f "$COMPOSE_FILE" build spring-app-api
  fi

  echo ">>> [2/3] 인프라 기동 및 초기 더미 이미지 MinIO 시딩 실행 중..."
  docker compose -f "$COMPOSE_FILE" up -d db mongodb redis elasticsearch kafka minio minio-init logstash kibana

  docker compose -f "$COMPOSE_FILE" rm -sf spring-app-api
  DEV_DDL_AUTO=update DEV_SQL_INIT_MODE=never DEV_SEED_IMAGES=true \
    docker compose -f "$COMPOSE_FILE" up -d spring-app-api

  wait_for_spring_log "MinIO dummy image seeding completed" "상품 이미지 MinIO 시딩"

  echo ">>> [3/3] 안전 모드(DEV_SEED_IMAGES=false)로 복귀 중..."
  docker compose -f "$COMPOSE_FILE" rm -sf spring-app-api
  DEV_DDL_AUTO=update DEV_SQL_INIT_MODE=never DEV_SEED_IMAGES=false \
    docker compose -f "$COMPOSE_FILE" up -d spring-app-api

  wait_for_spring_log "Started LuckydokiApiApplication" "안전 모드 기동"
  print_minio_summary
  exit 0
fi

# 일반 실행 (안전 모드)
UP_ARGS=(-f "$COMPOSE_FILE" up -d)
if [[ "$BUILD_FLAG" == true ]]; then
  UP_ARGS+=(--build)
fi

echo ">>> [${ENV_MODE}] Docker Compose 실행 중... (docker compose ${UP_ARGS[*]})"
docker compose "${UP_ARGS[@]}"
docker compose -f "$COMPOSE_FILE" ps

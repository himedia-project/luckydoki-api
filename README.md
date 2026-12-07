
# 🎯 LuckyDoki - 실시간 커머스 플랫폼
![Luckydoki-MZ](https://github.com/user-attachments/assets/98c5b391-0a04-474b-8249-f87335ef8027)

LuckyDoki는 실시간 커머스 플랫폼으로, 대용량 트래픽 처리와 성능 최적화에 중점을 둔 종합 이커머스 솔루션입니다. 주요 기능으로는 상품 관리, 주문 및 결제 처리, 실시간 채팅, 푸시 알림, AI 챗봇, 검색 시스템, 소셜 로그인, 쿠폰 발급 시스템, 커뮤니티 등이 있습니다. 사용자, 판매자, 관리자 간의 효율적인 상호작용을 지원하는 다양한 기능을 제공합니다.

* 일반 사용자: 상품 구매, 리뷰 작성, 커뮤니티 활동, 채팅 등을 수행하는 고객
* 판매자(셀러): 상품 등록, 판매, 주문 관리, 재고 관리 등을 담당하는 판매자
* 관리자: 플랫폼 전체 관리, 상품 승인, 통계 관리, 마케팅 등을 담당하는 관리자

📌 시연영상 - https://www.youtube.com/watch?v=3pSpCyMeNsg&list=PLrtykmiaS87ui_Krh9-BV6cQjmIm2siSH

<br>

## 프로젝트 핵심 목표
- 대용량 트래픽 처리와 성능 최적화에 중점을 둔 실시간 커머스 플랫폼 구축
- 분산 환경에서의 데이터 일관성과 동시성 제어
- 실시간 커뮤니케이션 처리 및 검색 기능 고도화
- AI 기반 챗봇 지원 및 비즈니스 인사이트 보고서 생성


<br>

## 📂 프로젝트 구조

 * 사용자: www.luckydoki.shop
 * 관리자: www.admin.luckydoki.shop
 * swagger: https://api.luckydoki.shop/swagger-ui/index.html

```mermaid
graph TD
    A[사용자 웹] --> B[API Gateway]
    C[관리자 웹] --> B
    B --> D[메인 API 서버]
    B --> E[AI API 서버]
    D --> F[(MySQL)]
    D --> G[(Redis)]
    D --> H[(MongoDB)]
    E --> I[(PGVector)]
    E --> J[OpenAI API]
    D --> K[Kafka]
    D --> L[Elasticsearch]
```

### Backend Repositories
1. **[luckydoki-api](https://github.com/himedia-project/luckydoki-api)**
   - 메인 백엔드 API 서버
   - Spring Boot 3.4.2, Java 17 기반
   - 주요 기능: 인증/인가, 상품/주문 관리, 결제, 알림

2. **[luckydoki-ai-api](https://github.com/himedia-project/luckydoki-ai-api)**
   - AI 서비스 전용 백엔드 서버
   - OpenAI, PGVector 기반 RAG 시스템
   - 챗봇, admin 비즈니스 보고서 작성

### Frontend Repositories
1. **[luckydoki-user](https://github.com/himedia-project/luckydoki-user)**
   - 사용자용 웹 클라이언트
   - React.js 기반 SPA
   - 기술 스택:
     - JavaScript/React.js
     - CSS Modules
     - WebSocket 클라이언트
     - FCM 클라이언트

2. **[luckydoki-admin](https://github.com/himedia-project/luckydoki-admin)**
   - 관리자용 대시보드
   - React.js 기반 어드민 패널
   - 기술 스택:
     - JavaScript/React.js
     - 실시간 대시보드 대시보드
     - 문서 생성, 비즈니스 보고서, 상품 엑셀 upload/download
     - 관리자 권한으로 각 도메인 관리

<br>

## 기획도(feat.Figma) && ERD

### 1. 기획도
https://www.figma.com/design/fKeAplwU25tyqQQlonz3oI/luckydoki?node-id=0-1&t=gSTm0qvqKv7m1rM5-1

### 2. ERD
![image](https://github.com/user-attachments/assets/bc350313-df65-44f8-92aa-82459ebcdc4b)



<br>

## 🔑 KEY SUMMARY

### 1. 실시간 처리 시스템

- WebSocket 기반 실시간 1:1 채팅
- Firebase Cloud Messaging 푸시 알림
- Redis 기반 실시간 인기 검색어 및 최근 본 상품
- mongoDB Atlas 기반 실시간 채팅 내역 저장

### 2. 검색 엔진

- Elasticsearch 한글 형태소 분석
- 통합 검색 (상품 + 커뮤니티)
- Google Translation API 자동 번역
- ELK 로깅 시스템 구축

### 3. 인증/보안

- JWT + Redis 기반 토큰 관리
- 분산 환경 세션 관리
- Spring Security 기반 인증/인가
- Oauth2 카카오, 구글 로그인 인증

### 4. 대용량 처리

- Kafka 기반 쿠폰 발급 시스템
- Redisson 분산락 동시성 제어
- CloudFront CDN 이미지 최적화

### 5. AI 챗봇, 비즈니스보고서

- RAG 아키텍처: OpenAI GPT 모델 기반 챗봇 시스템
- PGVector: 벡터 데이터베이스 기반 유사도 검색 구현
- AI 비즈니스 보고서: 판매 데이터 분석 및 자동 인사이트 도출

<br>

## 🔧 기술적 고도화

### 1. 분산 처리 아키텍처
- Redis로 refreshToken 관리 및 실시간인기검색어 저장
- Kafka를 통한 관리자 쿠폰 등록 비동기 처리
- Redisson 분산락으로 사용자 쿠폰 등록 데이터 정합성 보장

### 2. 모니터링 및 로깅
- ELK 스택 구축 (Elasticsearch, Logstash, Kibana)으로 로그관리
- 로그 중앙화 및 실시간 모니터링
- Kibana 대시보드를 통해 실시간 성능 모니터링이 가능

### 3. 캐싱 전략
- 검색 결과(현재 커뮤니티만) Redis로 캐싱 
- CloudFront CDN 엣지 캐싱으로 이미지 로딩 개선

### 4. 실시간 양방향 채팅
 - WebSocket을 통해 실시간 양방향 1:1 채팅 경험을 제공합니다. 
 - STOMP 프로토콜을 활용하여 구조화된 메시징 시스템을 구현
 - Firebase Cloud Messaging(FCM)을 통해 모바일 및 웹 클라이언트에 푸시 알림을 효율적으로 전송

### 5. AI 챗봇 시스템
- **RAG(Retrieval-Augmented Generation) 아키텍처**
- OpenAI GPT 모델 기반 자연어 처리
- MongoDB Atlas 로 챗봇 채팅 내역 기록/관리 
- 프롬프트 개선으로 정확한 응답 생성


<br>

## 🚨 트러블 슈팅

### 1. 대용량 쿠폰 발급 시스템
- **문제**: 동시 다발적 쿠폰 발급 요청으로 인한 성능 저하
- **해결**: 
  - admin단 -> Kafka를 도입하여 비동기 처리
  - user단 -> Redisson 분산락으로 동시성 제어
  - 처리량 300% 향상

### 2. 실시간 검색 성능
- **문제**: 한글 검색 시 정확도 및 속도 저하
- **해결**:
  - Elasticsearch 한글 형태소 분석기 적용
  - 검색 결과 캐싱 도입
  - 응답 시간 70% 개선

### 3. 이미지 로딩 최적화
- **문제**: 대용량 이미지로 인한 페이지 로딩 지연
- **해결**:
  - CloudFront CDN 도입
  - 이미지 최적화 및 압축
  - 로딩 시간 60% 단축

### 4. Toss 결제로직 내 성능개선
- **문제**: 결제 처리 순차적 실행 비효율
- **해결**:
  - Executor 인터페이스 활용 비동기 처리
  - 병렬 처리 가능 로직 분리 (cart, order, notification, coupon)


### 5. AI 응답 생성 최적화
- **문제**: 
  - RAG 시스템의 높은 지연 시간
  - 부정확한 컨텍스트 참조
- **해결**:
  - 벡터 검색 인덱스 최적화
  - 컨텍스트 윈도우 사이즈 조정
  - 응답 시간 50% 개선, 정확도 30% 향상

<br>

## CI/CD 배포 아키텍쳐
- GitHub Actions를 통한 자동화된 빌드/배포
- Docker 컨테이너화로 일관된 환경 제공
- AWS Route53를 도메인 기반 라우팅 설정

![luckydoki_아키텍쳐_v1](https://github.com/user-attachments/assets/6238b7d6-411c-4931-aac2-5ca7bf18ba98)



<br>

## 🛠 기술 스택
* 언어 및 프레임워크: Java 17, Spring Boot 3.4.2
* 데이터베이스:
    * MySQL: 주요 관계형 데이터 저장
    * MongoDB: 채팅 기록 등 문서 기반 데이터 저장
    * Redis: 캐싱, 세션 관리, 실시간 데이터 처리
    * Elasticsearch: 검색 엔진
    * PGVector: AI 챗봇용 벡터 데이터베이스
* 메시지 큐: Kafka (쿠폰 발급 등 비동기 처리)
* 인증/보안: Spring Security, JWT, OAuth2
* 클라우드/인프라: AWS, CloudFront CDN
* 모니터링: ELK 스택 (Elasticsearch, Logstash, Kibana)
* 실시간 통신: WebSocket, Firebase Cloud Messaging
* AI/ML: OpenAI GPT, RAG 아키텍처
* 기타:
    * Google Translation API
    * Redisson (분산 락)
    * Querydsl (타입 안전 쿼리)

<br>

## 🚀 실행 방법 (Docker Compose & `run.sh`)

### 1. 사전 준비
- 프로젝트 루트에 `.env` 파일을 생성하고 환경변수를 설정합니다.
- 선택 연동 파일 (필요 시 `src/main/resources/` 하위에 배치):
  - `firebase-service-account.json` (FCM 푸시 알림 사용 시; 파일이 없으면 초기화만 건너뛰고 정상 기동)
  - `google-translation-account.json` (Google Translation API 번역 기능 사용 시)

### 2. 환경별 구성
| 환경 | Compose 파일 | Spring 프로파일 | 구성 요약 |
| --- | --- | --- | --- |
| **개발 (`dev`)** | `docker-compose.dev.yml` | `application-dev.yml` (`dev`) | MySQL(`3308`), MongoDB(`27017`), Redis(`6379`), Elasticsearch(`9200`), Kafka KRaft(`9092`), MinIO(`9000`/`9001`), Logstash, Kibana(`5601`), `spring-app-api`(`8080`) |
| **운영 (`prod`)** | `docker-compose.prod.yml` | `application-prod.yml` (`prod`) | 외부 RDS / MongoDB Atlas 연동 전제, Redis / Elasticsearch / Kafka KRaft / MinIO / Logstash / Kibana / `spring-app-api`(`8080`) |

### 3. `run.sh` 사용법 (Git Bash / Linux / macOS)
```bash
# 1) dev 환경 일반 실행 (안전 모드: ddl-auto=update, sql.init.mode=never)
./run.sh

# 2) dev 이미지 재빌드 후 실행
./run.sh --build

# 3) dev DB 초기화 (create + data.sql + NotProd + 엑셀 상품 이미지 MinIO 시딩) 후 안전 모드 자동 복귀
./run.sh --init-db
./run.sh --init-db -y        # 확인 프롬프트 생략
./run.sh --init-db --build   # 이미지 재빌드 포함 초기화
./run.sh --init-images       # 기존 DB 유지 + 엑셀 상품 이미지만 MinIO에 보충 시딩

# 4) prod 환경 실행 (--prod에서는 --init-db 자동 차단)
./run.sh --prod --build

# 5) 상태 확인 / 실시간 로그 / 종료
./run.sh --status
./run.sh --logs
./run.sh --down
```

### 4. `run.sh` 옵션 정리
| 옵션 | 설명 |
| --- | --- |
| `--dev` | 개발 환경 사용 (기본값, `docker-compose.dev.yml`) |
| `--prod` | 운영 환경 사용 (`docker-compose.prod.yml`) |
| `--build`, `-b` | `spring-app-api` 이미지를 다시 빌드 후 실행 |
| `--init-db` | (`dev` 전용) 기존 테이블 재생성(`create`) + `sql/data.sql` + `InitData` + 더미 이미지(상품 743·커뮤니티 196·카테고리 9·이벤트 7·기본 프로필 3) MinIO 시딩(기존 파일 스킵) 후 안전 모드(`update` + `never`)로 복귀 및 건수 검증 |
| `--init-images` | (`dev` 전용) 기존 DB 유지 상태에서 더미 이미지(상품·커뮤니티·카테고리·이벤트·기본 프로필)를 MinIO에 보충 시딩 후 안전 모드로 복귀 |
| `-y`, `--yes` | `--init-db` 실행 시 확인 프롬프트 생략 |
| `--down` | 컨테이너 중지 및 제거 (`docker compose down`) |
| `--logs` | `spring_app_api` 실시간 로그 출력 |
| `--status` | 컨테이너 상태 확인 (`docker compose ps`) |
| `-h`, `--help` | 도움말 출력 |

### 5. 주요 로컬 접속 정보 (`dev`)
- **Swagger UI**: `http://localhost:8080/swagger-ui/index.html`
- **MinIO Console**: `http://localhost:9001` (S3 API: `http://localhost:9000`, 기본 계정: `luckydoki` / `luckydoki1234`)
- **Kibana**: `http://localhost:5601`
- **Elasticsearch**: `http://localhost:9200`
- **MySQL**: `localhost:3308` / **Redis**: `localhost:6379` / **Kafka**: `localhost:9092`

<br>

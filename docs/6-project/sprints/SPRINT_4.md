# Sprint 4 — 고급 기능 & 인프라 (계획, 일부 선행 완료)

> 옛 `docs/SPRINTS.md`·`docs/TASKS.md`의 Sprint 4 내용. **v1.0에는 선행 완료한 `TSK-INF-005`(Docker Compose)와 `TSK-INF-006`의 CI만 포함된다.** 남은 항목은 [BACKLOG.md](../BACKLOG.md)로 옮겨 다음 버전에서 진행한다.

## 🚀 Sprint 4: Advanced Features, AI & Infra (고급 기능 & 인프라) [PLANNED]

- **Sprint Goal**: AI 추천 알고리즘 및 캐싱/인프라 고도화.
- **주요 구현 항목**:
  - OpenAI API 기반 맞춤형 AI 장소 추천 파이프라인
  - Redis Caching (장소 검색 및 JWT 세션)
  - Elasticsearch 전문 검색 도입
  - ~~Docker Compose Production 환경~~ ✅ 선행 완료 (2026-11-20, `TSK-INF-005`), AWS 배포 및 CI/CD 파이프라인

## Sprint 4. Advanced AI, Infra & Production (고급 기능 & 인프라) [PLANNED]

### Feature 4.1 AI Recommendation & Advanced Search
- [ ] `TSK-AI-001` OpenAI Pet-Tailored AI Place Recommendation Pipeline
- [ ] `TSK-INF-003` Redis Caching for Geo-search & JWT Tokens
- [ ] `TSK-INF-004` Elasticsearch Full-Text Search Integration

### Feature 4.2 Production Infra & Monitoring
- [x] `TSK-INF-005` Docker Compose Production Environment Setup — **완료 (2026-11-20, 아래 "완료 기록" 참조)**
  - DB(PostgreSQL 17 + PostGIS 3.5)·Redis·백엔드(Spring Boot jar, 내장 Tomcat)·프런트(Nginx) 4개 컨테이너, `docker compose up -d --build` 한 번으로 실행, `http://localtest.me` 단일 주소로 서비스(Kakao 도메인 제약으로 localhost 대신 사용).
- [ ] `TSK-INF-006` AWS Cloud Deployment & GitHub Actions CI/CD Pipeline — **CI 완료 (2026-11-23), AWS 배포(CD)는 남음**
  - **CI** (`.github/workflows/ci.yml`): `main`·`feature/**` push, `main` PR, 수동 실행 시 3개 작업을 병렬 실행 — 백엔드 테스트(`./gradlew test`), 프런트 단위 테스트·타입 검사·빌드(`npm test`, `npm run build`), E2E(`npm run e2e`). 실패 시 테스트 리포트/Playwright 리포트를 아티팩트로 7일 보관.
  - **DB**: `.github/scripts/start-db.sh`가 로컬과 같은 `postgis/postgis:17-3.5`를 같은 이름(`petspot-db`)·포트(5433)로 띄워, 테스트 설정·E2E 스크립트를 CI용으로 바꾸지 않았다(TSK-QA-002에 적어 둔 `TEST_DB_URL`/`E2E_DB_CONTAINER` 조정 불필요). DB 계정은 CI 전용 일회용 값.
  - **기타**: `backend/gradlew` 실행 권한을 git에 기록(리눅스 실행용).
  - **검증**: 첫 실행(run 45129026299) 3개 작업 모두 성공.
- [ ] `TSK-INF-007` Prometheus & Grafana Monitoring & APM Setup


## 완료 기록

### 2026-11-20 완료 기록: Docker Compose 전체 실행 환경 (`TSK-INF-005`)
- **구성**: `petspot-web`(Nginx 1.27, 호스트 80) → `/api/*`·`/swagger-ui`·`/v3/api-docs`를 `petspot-api`(Java 17 JRE, Spring Boot jar, `prod` 프로필, 호스트 8081)로 프록시 → `petspot-db`(postgis/postgis:17-3.5, 호스트 5433) / `petspot-redis`(Redis 7, 호스트 6379). 화면과 API가 같은 주소라 CORS 설정 변경 불필요. 전 컨테이너 `restart: unless-stopped`, 백엔드는 DB·Redis healthy 후 기동.
- **설정**: `application-prod.yml` 신규 — DB 비밀번호·JWT 키·TourAPI 키·메일 계정을 환경변수로 주입, SQL 로그 끔, 수집 배치 비활성. 비밀값은 루트 `.env`(gitignore)에서 읽고 항목은 `.env.example`에 정리. `frontend/.env.production`의 API 주소를 `/api/v1` 상대 경로로 변경. Kakao 지도 키는 프런트 이미지 빌드 시 build arg로 주입.
- **데이터**: Windows 개발 DB(PostgreSQL 17.10)를 `pg_dump`/`pg_restore`로 복사(장소 9,630곳, Flyway V1~V11). 이후 두 DB는 따로 움직인다.
- **발견한 문제**:
  - Spring Boot 플러그인 3.2.2의 `bootJar`가 Gradle 9.x에서 실패한다(`CopyProcessingSpec.getDirMode()` 제거). 작업 중 로컬 wrapper가 커밋 이력 없이 8.7 → 9.7.1로 바뀌어 있어 원래 8.7로 되돌렸다. wrapper를 9로 올릴 때는 Spring Boot도 함께 올려야 한다.
  - `package-lock.json`이 npm 11(Node 24)로 생성되어 있어 Node 20 이미지의 `npm ci`가 실패 → 프런트 빌드 이미지를 `node:24-alpine`으로 맞춤.
- **검증**: 홈·검색 화면(새로고침 포함) 200, 장소 검색·상세(TourAPI 지연 적재로 사진 5장 수신), 회원가입 → 로그인 → 대시보드·내 정보 조회, Swagger UI·OpenAPI 문서 확인. 백엔드 로그 오류 없음.
- **남은 사항**: Kakao 개발자 콘솔은 `localhost`를 사이트 도메인으로 받지 않으므로 `http://localtest.me`(127.0.0.1로 연결되는 공개 도메인)를 추가 등록하고 Docker 환경은 `http://localtest.me`로 접속(지도 화면 미확인), 메일 계정 미설정(비밀번호 찾기 메일 발송 불가), TourAPI 키 재발급 시 `.env`만 교체(`TSK-SEC-002`).


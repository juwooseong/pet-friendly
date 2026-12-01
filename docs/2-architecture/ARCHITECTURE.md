# 아키텍처 (ARCHITECTURE)

> v1.0.0 기준 실제 구성. 처음 설계(옛 `TECH_STACK.md`, `SYSTEM_DESIGN.md` 7장)는 [archive](../archive/)에 있다.

---

## 1. 전체 구성

```mermaid
flowchart LR
    User[브라우저<br/>데스크톱·휴대폰]
    subgraph Docker["Docker Compose"]
        Web["petspot-web<br/>Nginx + Vue 빌드 결과<br/>:80"]
        Api["petspot-api<br/>Spring Boot 3.2 (Java 17)<br/>:8081→8080"]
        Db[("petspot-db<br/>PostgreSQL 17 + PostGIS 3.5<br/>:5433")]
        Redis[("petspot-redis<br/>Redis 7<br/>(v1.0에서는 미사용)")]
        Uploads[/"review_uploads 볼륨<br/>리뷰 사진"/]
    end
    Tour["한국관광공사 TourAPI<br/>KorPetTourService2"]
    Kakao["카카오 지도 JS SDK"]
    Mail["SMTP 메일"]

    User -->|/| Web
    User -.->|지도 타일| Kakao
    Web -->|/api, /swagger-ui| Api
    Api --> Db
    Api --> Uploads
    Api -->|매일 03:00 배치<br/>상세 첫 조회| Tour
    Api -->|비밀번호 재설정 링크| Mail
```

- 접속 주소: `http://localtest.me` (카카오 콘솔이 `localhost`를 등록받지 않아 127.0.0.1로 연결되는 공개 도메인 사용)
- 배포·설정은 [DEPLOYMENT.md](../5-operations/DEPLOYMENT.md)

## 2. 기술 스택

| 영역 | 사용 기술 |
|---|---|
| 프런트엔드 | Vue 3 (Composition API, `<script setup lang="ts">`), TypeScript 5, Vite 5, Pinia, Vue Router 4, Axios, Tailwind CSS 4, Remix Icon, 카카오 지도 JS SDK |
| 백엔드 | Spring Boot 3.2.2, Java 17, Spring Security + JWT (jjwt 0.12), Spring Data JPA, QueryDSL 5, Hibernate Spatial, Flyway, springdoc-openapi (Swagger) |
| DB | PostgreSQL 17 + PostGIS 3.5 (`GEOMETRY(Point, 4326)`, GIST 인덱스) |
| 테스트 | JUnit 5 + 실DB 통합 테스트, Vitest + Vue Test Utils, Playwright E2E |
| 인프라 | Docker Compose (4개 컨테이너), GitHub Actions CI |

## 3. 백엔드 구조

`backend/src/main/java/com/petspot/`

| 패키지 | 역할 |
|---|---|
| `api/` | 컨트롤러와 요청·응답 DTO (auth, dashboard, favorite, pet, place, review, user) |
| `application/` | 서비스 — 업무 흐름, 트랜잭션 |
| `domain/` | 엔티티·리포지토리 (user, pet, place, favorite, review). 모델은 [DOMAIN.md](DOMAIN.md) |
| `infrastructure/publicdata/` | TourAPI 클라이언트·DTO·매퍼, 동기화·정책·사진 서비스, 배치 (`TourDataBatch`) |
| `infrastructure/email/` | 메일 발송 |
| `global/` | 보안(JWT 필터), 설정, 공통 응답(`ApiResponse`), 예외(`BusinessException(ErrorCode)` 단일 처리), Swagger 설정 |

**주요 설계 결정** ([DECISIONS.md](DECISIONS.md))
- 위치 검색: PostGIS `ST_DWithin`/`ST_Distance` (QueryDSL 템플릿)
- 반려동물 정책: TourAPI `detailPetTour2`가 1차 출처, 모르면 `null` (ADR-007, 009)
- 장소 소개·운영시간·사진: 상세 화면 첫 조회 때 받아 저장 (ADR-010)
- 장소 목록: 날짜별 증분 동기화, 숨김 장소는 삭제하지 않고 숨김 (ADR-014)
- 인증: JWT + 토큰 버전으로 비밀번호 변경 시 기존 토큰 무효화 (ADR-013)

## 4. 프런트엔드 구조

`frontend/src/`

| 폴더 | 역할 |
|---|---|
| `pages/` | 화면 ([SCREENS.md](../1-product/SCREENS.md)) |
| `components/` | 공용 컴포넌트 (`PlaceImage`, `PhotoViewer`, `CharacterIllust`, `BrandLogo` 등) |
| `stores/` | Pinia — `authStore`, `petStore`, `placeStore`(검색 상태 유지), `favoriteStore` |
| `api/` | Axios 호출 |
| `types/` | API 응답 타입 |
| `assets/characters/` | 캐릭터 그림 (WebP) |

데이터 조회 위치 규칙(공유 데이터는 스토어, 한 화면 전용은 화면에서): [RULES.md](../4-development/RULES.md) 1.2

## 5. 비기능 목표와 현재

| 항목 | 목표 (처음 설계) | v1.0 현재 |
|---|---|---|
| 위치 검색 속도 | P95 < 50ms | 실데이터 응답 약 0.1초 (지도 재검색 기준, 측정 도구 없음) |
| 홈 첫 화면 (휴대폰 LCP) | - | 3.7초 → 1.8초 (`TSK-FE-028`) |
| 외부 API 장애 대응 | 캐시로 무중단 | 모든 조회는 우리 DB 기준. TourAPI 장애 시 상세 보강만 다음 조회로 미룸 |
| 가용성 | 99.99% | 로컬 Docker 운영. 클라우드 배포·모니터링은 v2.0 후보 |

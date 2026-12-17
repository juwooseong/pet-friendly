# PetSpot (펫스팟) — 반려동물 동반 장소 지도

> 한국관광공사 공공데이터를 정리해, **내 반려동물(크기·체중)과 함께 갈 수 있는 곳**을 찾아 주는 웹 서비스입니다.

**현재 버전: v2.0.0** (2026-12-18 릴리스, 안드로이드 앱 추가) · 반려동물 동반 장소 11,756곳 (한국관광공사 9,594 + 한국문화정보원 2,162) · 동물병원 5,267곳·동물미용 10,875곳 (행정안전부) · 산책 예보 (기상청·에어코리아) · 같이 다녀왔어요 방문자 기록·정보 제보(관리자 승인) · 안드로이드 앱(Expo, APK 직접 설치) · 관광공사·행정안전부 데이터 매일 자동 갱신

---

## 주요 기능

- **장소 탐색**: 키워드·카테고리·반려동물 크기로 찾기. 대표 반려동물 크기가 기본 조건이고, 허용이 확인된 곳을 먼저 보여 줍니다.
- **지도**: 카카오 지도에서 주변 장소 보기. 지도를 움직이면 그 영역을 다시 찾습니다.
- **장소 상세**: 동반 조건(허용 크기·체중 제한·실내 출입·필요 사항), 사진·운영시간, 길찾기, 공공데이터 출처
- **회원·반려동물**: 여러 마리 등록, 대표 반려동물 지정
- **즐겨찾기·리뷰**: 별점 리뷰와 사진 1장
- **캐릭터**: 웰시코기 콩이와 치즈냥이 나비

화면별 설명: [docs/1-product/SCREENS.md](docs/1-product/SCREENS.md)

## 기술 스택

| 영역 | 기술 |
|---|---|
| 프런트엔드 | Vue 3, TypeScript, Vite, Pinia, Tailwind CSS, 카카오 지도 |
| 백엔드 | Spring Boot 3.2, Java 17, Spring Security + JWT, JPA + QueryDSL, Flyway |
| DB | PostgreSQL 17 + PostGIS |
| 데이터 | 한국관광공사 TourAPI (반려동물 동반여행 서비스) |
| 인프라 | Docker Compose, GitHub Actions CI |

구성도: [docs/2-architecture/ARCHITECTURE.md](docs/2-architecture/ARCHITECTURE.md)

## 실행

```bash
cp .env.example .env          # DB 비밀번호, JWT 키, TourAPI 키, 카카오 키 등 입력
docker compose up -d --build
```

- 화면: http://localtest.me
- API 문서(Swagger): http://localtest.me/swagger-ui/index.html

환경변수와 로컬 개발 방법: [docs/5-operations/DEPLOYMENT.md](docs/5-operations/DEPLOYMENT.md)

## 테스트

```bash
cd backend && ./gradlew test      # 백엔드 (Docker의 petspot-db 필요)
cd frontend && npm test           # 프런트
cd frontend && npm run e2e        # E2E
```

자세히: [docs/4-development/TESTING.md](docs/4-development/TESTING.md)

## 문서

전체 안내는 **[docs/README.md](docs/README.md)** 에 있습니다.

| 보고 싶은 것 | 문서 |
|---|---|
| 무엇을 만들었나 | [결과 보고서](docs/7-reports/PROJECT_REPORT.md) |
| 다음에 무엇을 하나 | [로드맵](docs/6-project/ROADMAP.md) · [백로그](docs/6-project/BACKLOG.md) |
| 무엇이 바뀌었나 | [변경 이력](docs/6-project/CHANGELOG.md) |
| 왜 이렇게 만들었나 | [설계 결정 (ADR)](docs/2-architecture/DECISIONS.md) |

## 프로젝트 구조

```
pet-friendly/
├── backend/          Spring Boot API, 공공데이터 배치
├── frontend/         Vue 3 화면, E2E 테스트
├── docker/           DB 초기화 스크립트
├── docs/             문서 (docs/README.md)
├── .ai/              AI 작업 지침과 프롬프트
├── .github/          CI
├── docker-compose.yml
└── .env.example
```

## 데이터 출처

장소·사진·반려동물 정보: 한국관광공사 TourAPI (공공누리 제1·3유형). 출처 표시와 변경금지 규칙은 [docs/3-data/DATA_SOURCES.md](docs/3-data/DATA_SOURCES.md).

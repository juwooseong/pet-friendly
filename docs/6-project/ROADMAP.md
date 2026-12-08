# 로드맵 (ROADMAP)

PetSpot은 **v1.0.0**(Sprint 0~3 결과)으로 첫 개발을 마감하고, 이후 기능은 **버전 단위**로 계획·개발·릴리스한다.

---

## 1. 버전 규칙

[Semantic Versioning](https://semver.org/)을 따른다. 태그 규칙은 [GIT_WORKFLOW.md](../4-development/GIT_WORKFLOW.md) 5장.

| 올리는 자리 | 언제 | 예 |
|---|---|---|
| MAJOR | 기존과 호환되지 않는 API 변경, 서비스 성격이 바뀌는 큰 개편 | `v2.0.0` |
| MINOR | 기능 추가 (하위 호환) | `v1.1.0` |
| PATCH | 버그 수정만 | `v1.0.1` |

**버전 하나의 진행 순서**
1. [BACKLOG.md](BACKLOG.md)에서 항목을 골라 아래 "버전 계획"에 목표·범위·하지 않을 것을 적는다.
2. 기능 브랜치로 개발한다 (`feature/ai-tsk-xxx`, 지금 방식 그대로).
3. 끝나면 [CHANGELOG.md](CHANGELOG.md)에 버전 항목을 쓰고, 상시 문서(README, 설계·데이터·운영 문서)를 최신으로 고친다.
4. `frontend/package.json`·`backend/build.gradle` 버전을 올리고 `git tag vX.Y.Z`.

Task 번호(`TSK-BE-037` 등)는 버전과 상관없이 계속 이어서 쓴다.

---

## 2. 버전 현황

| 버전 | 주제 | 상태 |
|---|---|---|
| **v1.0.0** | MVP — 공공데이터 장소 탐색·지도·상세, 회원·반려동물·즐겨찾기·리뷰, 디자인 개편, Docker·CI | ✅ 릴리스 (2026-12-08) |
| v1.1.0 | 사진·데이터 보강 | 계획 |
| v1.2.0 | 주변 편의 (동물병원·산책 지수) | 계획 |
| v1.3.0 | 사용자 참여 (같이 다녀왔어요·정보 제보) | 계획 |
| v2.0.0 | 고도화 (AI 추천, 캐시·검색엔진, 클라우드 배포·모니터링) | 계획 |

### v1.0.0 — MVP (Sprint 0~3)
| Sprint | 기간 | 내용 | 기록 |
|---|---|---|---|
| Sprint 0 | 2026-08 초 | 개발 환경, DB/PostGIS, 프로젝트 뼈대 | [SPRINT_0](sprints/SPRINT_0.md) |
| Sprint 1 | 2026-08 ~ 11 | 공공데이터 수집, 위치 검색 API (+ TourAPI 실검증·전국 적재) | [SPRINT_1](sprints/SPRINT_1.md) |
| Sprint 2 | ~ 2026-11-19 | 리뷰·마이페이지·대시보드 API, 통합 테스트, Swagger | [SPRINT_2](sprints/SPRINT_2.md) |
| Sprint 3 | ~ 2026-11-24 | 프런트 9개 화면, 계정 복구, 지도, 모바일, 디자인 개편 | [SPRINT_3](sprints/SPRINT_3.md) |
| (Sprint 4 선행) | 2026-11-20 ~ 23 | Docker Compose 실행 환경, GitHub Actions CI | [SPRINT_4](sprints/SPRINT_4.md) |

결과 정리: [PROJECT_REPORT.md](../7-reports/PROJECT_REPORT.md)

**마감 절차** — 2026-12-08 완료 (`TSK-DATA-011` 2026-12-05 완료 확인 후 진행). 다음 버전도 같은 순서를 따른다.
1. 배치 로그와 DB로 쇼핑 정책 조회 완료 확인 (`pending = 0`, [RUNBOOK](../5-operations/RUNBOOK.md) 1장)
2. `TSK-DATA-011` 완료 기록 → [SPRINT_3](sprints/SPRINT_3.md), [BACKLOG](BACKLOG.md)에서 제거
3. [DATA_STATUS.md](../3-data/DATA_STATUS.md) 수치와 [PROJECT_REPORT.md](../7-reports/PROJECT_REPORT.md) 수치 갱신
4. 버전 표기 `1.0.0`: `frontend/package.json`(`package-lock.json` 포함), `backend/build.gradle`
5. [CHANGELOG.md](CHANGELOG.md) `[v1.0.0]` 제목에 릴리스 날짜, README "현재 버전" 갱신
6. main 병합 후 `git tag -a v1.0.0 -m "Release v1.0.0"` → `git push origin v1.0.0`

### v1.1.0 — 사진·데이터 보강 (계획)
- 사진 없는 장소 113곳 대응: 리뷰 사진을 대표 사진으로, 사진 대신 위치 지도 그림
- 한국문화정보원 "반려동물 동반 가능 문화시설" 데이터 검토·연동 (카페·식당·숙박 정책 보강)
- 검색 정렬에서 사진 있는 장소를 같은 순위 안에서 먼저

### v1.2.0 — 주변 편의 (계획)
- 근처 동물병원·미용실 (행정안전부 인허가 데이터)
- 오늘 산책 지수 (기상청 단기예보 + 에어코리아)

### v1.3.0 — 사용자 참여 (계획)
- 리뷰에 "같이 다녀왔어요"(반려동물 크기·실내 출입) 기록
- 동반 조건 정보 수정 제보와 관리자 승인

### v2.0.0 — 고도화 (계획, 옛 Sprint 4)
- AI 맞춤 장소 추천, Redis 캐싱, Elasticsearch 검색
- 클라우드 배포(CD), 모니터링

---

## 3. 작업 규칙

- **Task 구조**: 기능 묶음 → Task (`TSK-영역-번호`). 영역: `BE` 백엔드, `FE` 프런트, `DATA` 공공데이터, `INF` 인프라, `QA` 테스트, `SEC` 보안, `DES` 디자인, `AI`.
- **우선순위**: `P0` 막힘·필수, `P1` 주요 기능·UX, `P2` 부가·다듬기, `P3` 있으면 좋음.
- **완료 기준 (공통)**
  - Task의 완료 기준(DoD)을 모두 충족하고 해당 버전 기록에 체크한다.
  - 백엔드 `./gradlew test`, 프런트 `npm test`·`npm run build` 통과 (CI 통과).
  - 결정이 있으면 [DECISIONS.md](../2-architecture/DECISIONS.md)에 ADR로 남긴다.
  - 커밋 후 main에 병합한다.

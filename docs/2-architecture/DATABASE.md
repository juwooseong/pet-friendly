# 데이터베이스 (DATABASE)

> v1.0.0 기준. PostgreSQL 17 + PostGIS 3.5. 스키마는 Flyway가 관리한다 (`backend/src/main/resources/db/migration/`). 엔티티 의미는 [DOMAIN.md](DOMAIN.md).

---

## 1. DB 구성

| DB | 용도 | 위치 |
|---|---|---|
| `petspot_db` | 운영(Docker)·로컬 개발 | `petspot-db` 컨테이너, 호스트 포트 5433 |
| `petspot_test` | 백엔드 테스트 전용 (개발 데이터와 분리, `TSK-QA-003`) | 같은 컨테이너 |

## 2. 테이블

| 테이블 | 내용 | 주요 인덱스 |
|---|---|---|
| `users` | 회원 | email·nickname 유니크 |
| `pets` | 반려동물 | `idx_pets_user_id`, `idx_pets_user_representative` |
| `places` | 장소 (공공데이터). `data_source`로 출처 구분: `TOURAPI`·`KCISA`(문화정보원, ID `kcisa:` 접두어)·`MOIS`(행정안전부 인허가 동물병원, ID `mois:` + 관리번호)·NULL(직접 등록) | `idx_places_location` (GIST, 위치 검색), `idx_places_category`, `idx_places_data_source`, `idx_places_pet_policy_pending` (정책 미조회 장소, 부분 인덱스) |
| `favorites` | 즐겨찾기 | `idx_favorite_user`, `idx_favorite_place` |
| `reviews` | 리뷰 (소프트 삭제) | `idx_review_place`, `idx_review_user` |
| `place_reports` | 정보 수정 제보 (대기·승인·거절, 제보 값 jsonb) | `uk_place_reports_pending_user_place` (대기 중 한 사람·장소 1건, 부분 유니크), `(user_id, created_at)`, `(status, created_at)` |
| `place_confirmations` | "아직 그대로예요" 확인 (`TSK-BE-049`) | `uk_place_confirmations_user_place_day` (한 회원·장소·날짜 1건), `(user_id, confirmed_on)` |
| `password_reset_tokens` | 비밀번호 재설정 토큰 (해시) | `(user_id, created_at)` |
| `refresh_tokens` | 갱신 토큰 (SHA-256 해시, 발급 당시 `token_version`, 폐기 시각·이유 `ROTATED`/`LOGOUT`/`REUSED`/`INVALID`). 회원이 새로 발급받을 때 그 회원의 만료된 것은 지움 | `token_hash` 유니크, `(user_id)` |
| `public_data_sync_state` | 공공데이터 증분 동기화 진행 날짜 | - |

`places`의 JSONB 컬럼: `allowed_sizes`(허용 크기 목록), `pet_policy_detail`(정책 해석 결과·원문), `detail_info`(홈페이지·주차 등), `gallery_images`(상세 사진 목록).

## 3. 마이그레이션 이력

| 버전 | 내용 | 관련 |
|---|---|---|
| V1 | 초기 스키마 (users, pets, places, place_reviews — V17에서 삭제), PostGIS 확장, 위치 인덱스 | Sprint 0 |
| V2 | users 상태·가입 경로 | |
| V3 | users 탈퇴 시각 | |
| V4 | pets 성별·생일·중성화·대표 여부 | |
| V5 | favorites | |
| V6 | reviews (별점 1~5, 소프트 삭제) | |
| V7 | users 비밀번호 강제 변경 | 계정 복구 |
| V8 | 리뷰 없는 장소 평점 0.0 통일 | `TSK-BE-032` |
| V9 | 반려동물 정책 동기화 (pet_policy_detail·source·synced_at) | `TSK-DATA-010`, ADR-009 |
| V10 | 상세 정보 조회 시각 (detail_synced_at) | ADR-010 |
| V11 | 장소 유형·작은 사진·공공누리 유형·부가 정보·상세 사진 | ADR-011, 012 |
| V12 | users 토큰 버전 | `TSK-SEC-001`, ADR-013 |
| V13 | password_reset_tokens | `TSK-SEC-003` |
| V14 | 증분 동기화 (hidden_at, public_data_modified_at, public_data_sync_state) | `TSK-DATA-012`, ADR-014 |
| V15 | 사진 주소 https 변환, 빈 값 정리, 상세 사진으로 대표 사진 채움 | `TSK-DATA-013` |
| V16 | 장소 출처 `data_source` (기존 공공데이터 장소는 `TOURAPI`) | `TSK-DATA-016`, ADR-016 |
| V17 | 쓰지 않는 `place_reviews` 테이블 삭제 | 기술 부채 정리 |
| V18 | reviews 같이 다녀왔어요 기록 (`visit_pet_size`·`visit_pet_weight_kg`·`visit_indoor`, 셋이 함께 있거나 함께 없음) | `TSK-BE-044`, ADR-018 |
| V19 | `place_reports` 정보 수정 제보 | `TSK-BE-045`, ADR-018 |
| V20 | 관리자 제보 처리: `places.admin_hidden_at`·`admin_locked_fields`, `place_reports.applied_changes` | `TSK-BE-046`, ADR-018 |
| V21 | `refresh_tokens` 갱신 토큰 | `TSK-BE-048`, ADR-019 |
| V22 | 정보 최신성: `places.last_confirmed_at`(방문자 확인일, 지금까지의 승인된 제보·방문 기록으로 채움), `place_confirmations` | `TSK-BE-049` |

## 4. 규칙

- 스키마 변경은 새 `V{n}__설명.sql`로만 한다. 이미 적용된 파일은 고치지 않는다.
- 좌표는 `latitude`/`longitude`와 `location`(Point, SRID 4326)을 함께 저장한다. 좌표 없는 장소는 적재하지 않는다 (ADR-008).
- 커스텀 쿼리(QueryDSL 템플릿, `@Query`, 정렬 변경)는 실DB 통합 테스트를 둔다 ([RULES.md](../4-development/RULES.md) 2.3).

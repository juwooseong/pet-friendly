# 도메인 모델 (DOMAIN)

> v1.0.0 실제 코드 기준 (`backend/src/main/java/com/petspot/domain/`). 처음 설계한 TypeScript 타입·`evaluatePetMatch`는 [archive/SYSTEM_DESIGN.md](../archive/SYSTEM_DESIGN.md)에 있다. 테이블 구조는 [DATABASE.md](DATABASE.md).

---

## 1. 엔티티 관계

```mermaid
erDiagram
    USER ||--o{ PET : "기른다"
    USER ||--o{ FAVORITE : "담는다"
    USER ||--o{ REVIEW : "쓴다"
    USER ||--o{ PASSWORD_RESET_TOKEN : "요청한다"
    PLACE ||--o{ FAVORITE : ""
    PLACE ||--o{ REVIEW : ""
    USER ||--o{ PLACE_REPORT : "제보한다"
    PLACE ||--o{ PLACE_REPORT : ""
```

## 2. 엔티티

### User (회원)
| 필드 | 설명 |
|---|---|
| email, nickname | 둘 다 중복 불가 |
| passwordHash | BCrypt. 규칙: 영문+숫자+특수문자 8~100자 (`PasswordPolicy`) |
| role / status / provider | `USER`·`ADMIN` / `ACTIVE`·`INACTIVE`·`WITHDRAWN` / `LOCAL`·`KAKAO`·`GOOGLE`(소셜 로그인은 미구현) |
| passwordChangeRequired | 관리자 임시 비밀번호 발급 시 강제 변경용 |
| tokenVersion | 비밀번호가 바뀌면 1 올림 → 이전 JWT 무효 (ADR-013) |

### Pet (반려동물)
| 필드 | 설명 |
|---|---|
| name, species, breed, gender, birthDate, neutered, photoUrl | 기본 정보 |
| weightKg → sizeCategory | **서버가 체중으로 계산**: 10kg 이하 `SMALL`, 20kg 이하 `MEDIUM`, 초과 `LARGE` |
| representative | 회원당 대표 1마리. 대표 반려동물 크기가 검색 기본 조건 |

### Place (장소)
| 묶음 | 필드 | 설명 |
|---|---|---|
| 기본 | publicDataId, name, address, latitude/longitude, location(PostGIS Point) | TourAPI `contentid`. 좌표 없는 장소는 적재하지 않음 (ADR-008) |
| 분류 | contentTypeId → category, categoryName | 12·28→`PARK`(관광지·레포츠), 14→`CULTURE`, 15→`FESTIVAL`, 25→`COURSE`, 32→`HOTEL`, 38→`SHOPPING`, 39→`CAFE`(음식점·카페) (ADR-011) |
| 반려동물 정책 | allowedSizes, maxWeightLimitKg, isIndoorAllowed, isOutdoorAllowed, hasOffLeashZone, petPolicyDetail(원문·필요 사항), petPolicySource, petPolicySyncedAt | 아래 3장 |
| 상세 | description, operatingHours, phone, detailInfo, galleryImages, detailSyncedAt | 상세 화면 첫 조회 때 채움 (ADR-010) |
| 사진 | imageUrl, thumbnailUrl, imageCopyrightType | 공공누리 유형. 대표 사진이 없으면 상세 사진 첫 장 사용 |
| 평가 | rating, reviewCount | 리뷰 생성·수정·삭제 때 갱신. 리뷰 없으면 0.0 |
| 관리자 보호 | adminHiddenAt, adminLockedFields | 제보 승인으로 반영한 값 (`TSK-BE-046`). 폐업 승인은 `adminHiddenAt` → 동기화가 되살리지 않음. 전화·운영시간 승인은 `adminLockedFields`(`phone`·`operatingHours`) → 동기화가 덮어쓰지 않음. 동반 조건 승인은 `petPolicySource=ADMIN` |
| 동기화 | publicDataModifiedAt, hiddenAt | TourAPI가 숨기면 `hiddenAt` — 검색·지도·홈에서 제외, 상세는 유지 (ADR-014) |

### Favorite (즐겨찾기)
회원 × 장소, 중복 불가.

### Review (리뷰)
| 필드 | 설명 |
|---|---|
| rating | 1~5 |
| content | 본문 |
| imageUrl | 이 서버에 올린 사진 1장만 허용. 썸네일 주소는 파일 이름 규칙으로 계산 |
| visit | "같이 다녀왔어요" 기록 (선택, `TSK-BE-044`): 함께 간 반려동물의 크기·체중(기록한 때의 값)과 실내 함께 들어감(YES·NO·UNKNOWN). 내 반려동물만 고를 수 있다. 장소의 정책 칸은 바꾸지 않고 상세에서 "방문자 기록"으로 따로 모은다(ADR-018) |
| deleted | 소프트 삭제 |

### PlaceReport (정보 수정 제보, `TSK-BE-045`)
| 필드 | 설명 |
|---|---|
| type | `POLICY`(동반 조건)·`INFO`(전화·운영시간)·`CLOSED`(폐업·동반 중단) |
| proposed | 제보한 값 (jsonb, 바꾸자는 칸만) |
| description | 설명 500자 |
| status | `PENDING` → 관리자가 `APPROVED`(장소에 반영) 또는 `REJECTED`(사유). 처리자·처리 시각 |
| appliedChanges | 승인으로 바뀐 칸의 `{before, after}` (되돌리기용, `TSK-BE-046`) |

규칙: 승인 전에는 장소를 바꾸지 않는다. 같은 장소에 한 사람의 대기 제보는 1건(부분 유니크 인덱스), 한국 시간 하루 10건. 동물병원·미용은 동반 조건 제보를 받지 않는다.

### PasswordResetToken
재설정 링크 토큰. 해시만 저장, 30분, 1회용. 같은 계정 15분 3회 제한.

### PublicDataSyncState
장소 증분 동기화의 마지막 진행 날짜.

## 3. 반려동물 정책 규칙 (ADR-007, ADR-009)

| 값 | 뜻 |
|---|---|
| `null` | 모름 (근거 없음) — "허용"으로 보지 않는다 |
| `false` / 목록에 없음 | 근거 있는 불가 |
| `true` / 목록에 있음 | 근거 있는 가능 |

**크기 필터 검색** (`TSK-FE-019`)
1. 허용이 확인된 장소를 먼저
2. 크기 정보가 없는 장소는 뒤에 ("크기 조건 확인 필요" 배지)
3. 불가가 확인된 장소만 제외
4. `sizeVerifiedOnly=true`면 확인된 곳만

**검색 정렬 순서**: 크기 허용 확인 먼저(크기 조건 시) → 쇼핑 뒤로(카테고리 미선택 시) → 거리 또는 평점 → 리뷰 수 → id

**정책 출처 우선순위**: 관리자 입력 정책은 공공데이터 재조회로 덮어쓰지 않는다 (`petPolicySource`).

## 4. 처음 설계와 다른 점

- 장소별 PASS/WARN/DENY 판정(`evaluatePetMatch`)은 구현하지 않았다. 크기 필터와 배지로 대신한다.
- 예방접종·체크리스트 필드 대신 TourAPI 원문을 `petPolicyDetail`에 보존한다.
- `place_reviews` 테이블은 V1에서 만들었지만 쓰지 않아 V17에서 지웠다. 실제 리뷰는 `reviews`.

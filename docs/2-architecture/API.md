# API 목록 (API)

> v1.0.0 기준 요약. **정확한 요청·응답·오류 형식은 Swagger가 기준이다.**
> - Docker: `http://localtest.me/swagger-ui/index.html`
> - 로컬 개발: `http://localhost:8080/swagger-ui/index.html`
>
> 응답 형식(`ApiResponse`)과 오류 규칙은 [RULES.md](../4-development/RULES.md) 3장.

인증: 로그인 응답의 JWT를 `Authorization: Bearer {토큰}`으로 보낸다. "로그인" 열이 `-`이면 누구나 호출할 수 있다.

---

## 인증 `/api/v1/auth`
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| POST | `/register` | - | 회원가입 |
| GET | `/check-email` | - | 이메일 중복 확인 |
| GET | `/check-nickname` | - | 닉네임 중복 확인 |
| POST | `/login` | - | 로그인 (JWT 액세스 토큰 24시간 + 갱신 토큰 `refreshToken` 30일·`refreshExpiresIn`, `TSK-BE-048`) |
| POST | `/refresh` | - | `{refreshToken}` → 로그인과 같은 응답(새 액세스·새 갱신 토큰). 쓴 갱신 토큰은 폐기 — **갱신 요청은 한 번에 하나씩**: 교체된 토큰이 다시 오면 탈취로 보고 그 계정의 갱신 토큰을 모두 폐기. 만료·폐기·비밀번호 변경·탈퇴면 401 `AUTH_007` |
| POST | `/logout` | - | `{refreshToken}` 그 기기의 갱신 토큰만 폐기 (없거나 이미 폐기여도 200). 액세스 토큰은 클라이언트가 지움 |
| POST | `/find-id` | - | 닉네임으로 가려진 이메일 조회 |
| POST | `/find-password` | - | 비밀번호 재설정 링크 메일 발송 (항상 같은 성공 응답) |
| POST | `/reset-password` | - | 재설정 토큰으로 새 비밀번호 설정 |
| PATCH | `/password` | 필요 | 비밀번호 변경 (기존 액세스·갱신 토큰 모두 무효, 새 액세스·갱신 토큰 발급) |

## 장소 `/api/v1/places`
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| GET | `/search` | - | 장소 검색. 조건: `latitude`·`longitude`·`radiusKm`, `keyword`, `category`, `sizeCategory`, `sizeVerifiedOnly`, `maxWeight`, 정렬·페이지. 응답에 `dataSource`(TOURAPI·KCISA·MOIS)·`sourceUpdatedAt`(정보 기준 시각), 공식 사진(`imageUrl`)이 없으면 최신 리뷰 사진 `reviewImageUrl`·`reviewThumbnailUrl`(상세·대시보드·즐겨찾기도 같음). 카테고리 없으면 동물병원(`HOSPITAL`)·미용(`SALON`)은 빼고 쇼핑을 뒤로. `HOSPITAL`·`SALON`을 고르면 크기·체중 조건은 적용하지 않음(`TSK-BE-041`). 평점순이면 같은 평점 안에서 사진(리뷰 사진 포함) 있는 장소 먼저. `sizeCategory`를 주면 공식 크기 정보가 없는(`allowedSizes`=null) 장소 중 그 크기의 같이 다녀왔어요 기록(삭제 안 된 리뷰)이 있는 곳에 `visitorSizeConfirmed: true` — 정렬·`sizeVerifiedOnly`는 공식 정보만 그대로(`TSK-BE-047`) |
| GET | `/{placeId}` | - | 장소 상세. 처음 열면 TourAPI에서 소개·운영시간·사진을 받아 저장. `visitSummary`: 같이 다녀왔어요 집계(`count`, `sizeCounts` SMALL·MEDIUM·LARGE, `indoorYes`·`indoorNo`, `maxWeightKg`), 삭제한 리뷰는 빠짐. 목록에서는 null (`TSK-BE-044`) |
| GET | `/{placeId}/reviews` | - | 장소 리뷰 목록 |
| POST | `/{placeId}/confirmations` | 필요 | "아직 그대로예요" (`TSK-BE-049`): 방문자 확인일을 지금으로. 응답 `lastCheckedAt`·`lastCheckedBy`·`stale`·`alreadyConfirmedToday`. 한 장소에 한국 날짜 하루 한 번(같은 날 다시 보내면 바꾸지 않고 `alreadyConfirmedToday=true`), 하루 30곳 넘으면 429 `PLACE_002`. 숨긴 장소는 404. 달라졌으면 이 API 대신 제보. `/places/**` 아래지만 로그인 필요 |

정보 최신성 (`TSK-BE-049`): 검색·상세 응답에 `lastCheckedAt`(마지막 확인일 = 공식 기준일 `sourceUpdatedAt`과 방문자 확인일 중 늦은 때), `lastCheckedBy`(`OFFICIAL`·`VISITOR`), `stale`(1년보다 전이면 true, 날짜가 없으면 false). 방문자 확인일은 승인된 제보 반영, 같이 다녀왔어요 기록이 있는 리뷰 작성·수정, "아직 그대로예요"로 바뀐다.

## 대시보드·회원
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| GET | `/api/v1/dashboard` | 필요 | 홈: 대표 반려동물, 추천·인기·최근 장소 |
| GET | `/api/v1/users/me` | 필요 | 내 정보·대표 반려동물·통계 |
| PUT | `/api/v1/users/me` | 필요 | 닉네임·프로필 이미지 수정 (닉네임 중복 409) |

## 맞춤 추천
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| GET | `/api/v1/recommendations?lat=&lng=` | 선택 | 맞춤 추천(`TSK-BE-050`, ADR-020, 설계는 ROADMAP v2.1.0 "맞춤 추천 설계"). 응답 `mode`(`PET` 대표 반려동물 기준·`NO_PET`·`GUEST` 로그인 전), `pet`(이름·크기·체중), `weather`(오늘 산책 예보 등급, 못 받으면 null), `radiusKm`(10, 부족하면 30)·`expanded`, `places`(최대 10곳, 같은 유형 4곳까지, 쇼핑 2곳까지): `place`(검색 응답과 같은 모양, `distanceKm` 포함)·`score`(0~100)·`reasons`(이유 코드: `SIZE_OK`·`SIZE_UNKNOWN`·`NEAR`·`RAINY_INDOOR`·`GOOD_WALK`·`FRESH`·`VISITED`·`LIKE_TYPE`, 크기 정보 없음이 있으면 맨 앞, 나머지는 점수 큰 순)·`group`(전체 보기 묶음: `RAINY_INDOOR`·`GOOD_WALK`·`NEAR`·`RECENT`·`SIZE_CHECK`·`MORE`). 후보는 카페·숙박·공원·쇼핑·문화마다 반경 안 가까운 30곳. 들어갈 수 없다고 확인된 곳(허용 크기 `[]`·다른 크기만·체중 초과)·숨김·병원·미용 제외. 좌표는 한국 범위만(400) |

## 지역 모음 (`TSK-BE-051`, ADR-022)
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| GET | `/api/v1/areas` | - | 장소가 3곳 이상인 지역×유형 목록: `minPlaces`(3), `sidos[]`(`slug`·`name` 지금 이름·`label` 줄임, `types[]` 시도 전체 모음, `sigungus[]`(`slug`·`name`·`label` "서울 강남구"·`types[]`)). `types[]`는 `type`(주소 slug `cafe`·`hotel`·`park`·`culture`·`shopping`·`hospital`·`salon`)·`category`·`label`·`count` |
| GET | `/api/v1/areas/{sido}/{type}?page=&size=` | - | 시도 전체 모음 (예: `/areas/seoul/cafe`) |
| GET | `/api/v1/areas/{sido}/{sigungu}/{type}?page=&size=` | - | 시군구 모음 (예: `/areas/seoul/gangnam-gu/cafe`): `sido`·`sigungu`(`slug`·`name`·`label`)·`type`(`companion` 동반 장소인지 — 병원·미용 false)·`label`·`indexable`(3곳 이상, 아니면 화면이 noindex)·`summary`(`total`·`smallOnly`·`largeOk`·`sizeUnknown`·`indoorOk`·`recentlyConfirmed` 한 달 안 방문자 확인, 병원·미용은 크기·실내 0)·`places`(검색과 같은 모양 페이지, 크기 정보 있는 곳 → 평점 → 리뷰 수 → 사진 순, 기본 30·최대 100)·`otherTypes`(같은 지역 다른 유형 3곳 이상)·`nearby`(같은 시도 같은 유형 다른 시군구 3곳 이상, 많은 순 12개). 없는 slug나 장소가 없으면 404 |
| GET | `/api/v1/places/{placeId}/area` | - | 장소의 지역 경로(`TSK-FE-051`, 상세 "홈 › 서울 › 강남구 › 카페"): `sido`·`sigungu`(없으면 null)·`type`·`count`(이 장소가 속한 모음의 장소 수)·`indexable`. 주소를 읽을 수 없거나 모음에 없는 유형이면 `data=null`, 없는 장소는 404 |

**검색 로봇용 조각** (`TSK-BE-052`, ADR-022 — 프런트 nginx가 SSI로 index.html에 끼움, 모두 로그인 없이 `text/html`, 1시간 캐시)

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/v1/seo/place-head/{placeId}` | 장소 상세 `<head>`: 제목·설명·canonical·공유 미리보기 + 구조화 데이터(`TSK-BE-053`: 유형별 schema.org 형식·주소·좌표·전화·사진·리뷰가 있을 때만 평점·숙소는 `petsAllowed`, `BreadcrumbList`). 숨긴 장소 noindex(구조화 데이터 없음), 없는 장소 기본 제목 + noindex |
| GET | `/api/v1/seo/place-body/{placeId}` | 장소 상세 본문(`<div id="app">` 안): 지역 경로·이름·동반 조건·주소·전화·운영 시간·마지막 확인·방문자 기록·지역 모음 링크. 숨긴·없는 장소는 빈 본문 |
| GET | `/api/v1/seo/area-head?path=` | 지역 화면 `<head>`. `path`는 `/area` 뒤(`/seoul/gangnam-gu/cafe`, 비면 전국). 3곳 미만 모음·없는 지역은 `noindex, follow`. 구조화 데이터: 모음은 `BreadcrumbList`·`ItemList`(장소 100곳), 둘러보기는 `BreadcrumbList` |
| GET | `/api/v1/seo/sitemap.xml` | 사이트맵 색인(`TSK-BE-053`) → `sitemap-pages.xml`(공개 화면·지역 둘러보기·3곳 이상 모음) + `sitemap-places-{N}.xml`(장소 4만 곳씩). nginx가 `/sitemap*.xml`을 넘긴다 |
| GET | `/api/v1/seo/area-body?path=` | 지역 화면 본문: 모음은 경로·제목·조건 요약·장소 100곳(상세 링크)·다른 유형·근처·자주 묻는 질문, 둘러보기는 시도·시군구·유형 링크. 없는 지역은 빈 본문 |

**주소 규칙**: 장소 주소 첫 낱말 → 시도(옛 이름 `강원도`·`전라북도`, 줄임 `서울`·`경기`도 같은 곳, `광주광역시`·`전라남도`는 `전남광주통합특별시` `jeonnam-gwangju`), 둘째 낱말이 `…시/군/구`면 시군구(`경기도 수원시 영통구`는 수원시, 세종은 시도만). 시군구 slug는 로마자 표기 규칙(`Romanizer`: 종로 `jongno-gu`, 강릉 `gangneung-si`). 숨김·허용 크기 `[]`(동반 장소)는 뺀다. 서버가 전체 장소의 지역 칸을 메모리에 들고 10분마다 다시 센다.

## 산책 지수
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| GET | `/api/v1/walk-index?lat=&lng=` | - | 오늘 산책 지수(`TSK-BE-042`). 기상청 초단기실황(기온·강수·풍속)과 가장 가까운 측정소(30km 안, 점검 중이면 다음 측정소)의 미세먼지로 0~100점, 등급 `GOOD`·`NORMAL`·`BAD`·`VERY_BAD`(좋음·보통·나쁨·매우 나쁨, 80·60·40점 경계), 한 줄 안내 `message`, 감점 이유 `reasons`(큰 것부터), `weather`·`air` 원값. 한쪽을 받지 못하면 그 항목은 null이고 `partial=true`, 둘 다 못 받으면 503. 좌표는 한국 범위(위도 33~39, 경도 124~132)만. 날씨는 격자·발표 시각별, 미세먼지는 서버가 매시 25분부터 전국 측정값을 미리 받아 Redis에 1시간 담아 두고, 새 값을 받지 못하면 3시간 안의 직전 측정값을 쓴다(`air.measuredAt`으로 시각이 보임) |
| GET | `/api/v1/walk-forecast?lat=&lng=` | - | 산책 예보 오늘·내일·모레(`TSK-BE-043`). 기상청 단기예보(격자, 시간별 기온·강수 형태·강수확률·1시간 강수량·풍속·하늘)로 시간마다 아래 감점표 점수를 내고, 미세먼지는 에어코리아 예보(가장 가까운 측정소 주소의 권역, 19개 권역, PM10·PM2.5 중 나쁜 등급)를 그날 모든 시간에 쓴다. 날마다 `score`(07~21시 평균)·`grade`·`message`(앞에 "내일은" 등을 붙여 읽음)·`reasons`(자주 나온 2개)·최저/최고 기온·최대 강수확률·`precipitation`·`air`·`bestTime`(07~21시 중 이어진 두 시간 점수 합이 가장 큰 곳, 오늘은 지금 이후, `endHour` 전까지)·`prep`(최대 3개)·`hours`. 오늘 지난 시간은 그날 02시 발표로 채운다. 미세먼지 예보가 없는 날(모레는 17시 발표부터)은 `air=null`, `partial=true`. 날씨 예보를 못 받으면 503(`WALK_001`). 날씨는 격자·발표별 3시간, 미세먼지 예보는 1시간(실패 5분) Redis에 담아 둔다(키 `petspot:walk:*`, 배포 뒤에도 남음. Redis가 멈추면 캐시 없이 동작) |

**감점표** (`WalkIndexCalculator`): 기온 33℃ 이상 -60, 30~33 -40, 27~30 -20, 0~5 -5, -5~0 -15, -10~-5 -30, -10 미만 -50 · 비·눈 1시간 1mm 미만 -30, 1~5mm -50, 5mm 이상 -60, 빗방울·눈날림 -20 · 풍속 9m/s 이상 -15, 14m/s 이상 -35 · 미세먼지(PM10·PM2.5 중 나쁜 등급, 등급이 비면 값으로 계산) 보통 -5(문구 없음), 나쁨 -35, 매우 나쁨 -60.

## 반려동물 `/api/v1/pets`
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| POST | `` | 필요 | 등록 (크기는 체중으로 계산) |
| GET | `` | 필요 | 내 반려동물 목록 |
| GET | `/{petId}` | 필요 | 한 마리 조회 |
| PUT | `/{petId}` | 필요 | 수정 |
| DELETE | `/{petId}` | 필요 | 삭제 |
| PATCH | `/{petId}/representative` | 필요 | 대표 지정 |

## 즐겨찾기
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| POST | `/api/v1/favorites/{placeId}` | 필요 | 추가 |
| DELETE | `/api/v1/favorites/{placeId}` | 필요 | 삭제 |
| GET | `/api/v1/favorites/{placeId}` | 필요 | 이 장소를 즐겨찾기했는지 |
| GET | `/api/v1/users/me/favorites` | 필요 | 내 즐겨찾기 목록 |

## 리뷰
| 메서드 | 경로 | 로그인 | 설명 |
|---|---|---|---|
| POST | `/api/v1/reviews` | 필요 | 작성 (장소당 1개, 장소 평점 갱신). 선택 `visit: {petId, indoor}` — 내 반려동물의 지금 크기·체중을 저장, `indoor`(YES·NO·UNKNOWN) 생략은 UNKNOWN. 남의 반려동물이면 404 `PET_001`. 리뷰 응답에 `visit: {petSize, petWeightKg, indoor}` |
| PUT | `/api/v1/reviews/{reviewId}` | 필요 | 수정 (`imageUrl` 빈 문자열이면 사진 삭제). `visit`을 주면 새로 저장, 생략하면 그대로, `removeVisit: true`면 지움(둘을 함께 주면 400) |
| DELETE | `/api/v1/reviews/{reviewId}` | 필요 | 삭제 (소프트 삭제) |
| GET | `/api/v1/users/me/reviews` | 필요 | 내 리뷰 목록 |
| POST | `/api/v1/review-images` | 필요 | 리뷰 사진 올리기 (multipart `file`, JPG·PNG 10MB 이하) → `imageUrl`, `thumbnailUrl` |
| GET | `/api/v1/review-images/{fileName}` | - | 리뷰 사진 보기 (1년 캐시) |

## 정보 수정 제보 (`TSK-BE-045`, ADR-018)
관리자가 승인하기 전에는 장소 정보가 바뀌지 않는다.

| 메서드 | 경로 | 인증 | 설명 |
|---|---|---|---|
| POST | `/api/v1/places/{placeId}/reports` | 필요 | 제보 → 대기(`PENDING`). `type`: `POLICY`(`policy`: `allowedSizes`·`maxWeightKg`·`indoorAllowed`·`outdoorAllowed`·`leashFreeZone` 중 하나 이상, 빈 허용 크기는 400), `INFO`(`info`: `phone`·`operatingHours` 중 하나 이상), `CLOSED`(값 없음). 종류가 다른 값은 무시. `description` 500자. 동물병원·미용은 `INFO`·`CLOSED`만(400). 같은 장소에 내 대기 제보가 있으면 409 `REPORT_001`, 한국 시간 하루 10건 넘으면 429 `REPORT_002`. `/places/**` 아래지만 로그인 필요 |
| GET | `/api/v1/users/me/reports` | 필요 | 내 제보 목록 (최신순). `status`: `PENDING`·`APPROVED`·`REJECTED`(`rejectReason`), `proposed`(제보한 값), `placeName` |

## 관리자 제보 처리 `/api/v1/admin/reports` (`TSK-BE-046`, `ROLE_ADMIN`만)
| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `?status=PENDING&page=0&size=20` | 상태별 목록(최대 100개씩). 대기는 오래된 것부터, 처리된 것은 최근 처리 순. 항목마다 제보자 닉네임과 장소의 지금 값(`place`: 허용 크기·최대 체중·실내·야외·목줄 프리존·정책 출처·전화·운영시간·숨김·관리자 숨김). 대기 수는 `totalElements` |
| POST | `/{reportId}/approve` | 승인. 본문 생략 시 제보 값 그대로, `{policy}`·`{info}`를 주면 고친 값으로(제보와 같은 검사). POLICY: 준 칸만 바꾸고 정책 출처 `ADMIN`. INFO: 바꾸고 칸 잠금. CLOSED: 숨기고 관리자 숨김. 응답 `appliedChanges`(칸별 이전·새 값). 이미 처리했으면 409 `REPORT_004` |
| POST | `/{reportId}/reject` | 거절 `{reason}`(필수, 500자). 장소는 그대로, 사유는 제보자의 내 제보에 보임 |

## 공통 오류
| 상태 | 언제 |
|---|---|
| 400 | 입력 검사 실패, 잘못된 UUID·JSON, 다른 사이트 사진 주소, JPG·PNG가 아닌 사진, 만료·사용된 재설정 토큰 |
| 401 | 토큰 없음·만료·무효(비밀번호 변경 전 토큰), 쓸 수 없는 갱신 토큰 (`AUTH_007`) |
| 403 | 다른 사람의 반려동물·리뷰, 임시 비밀번호 변경 전 일반 API, 일반 회원이 관리자 API (`AUTH_006`) |
| 404 | 없는 장소·반려동물·리뷰 |
| 409 | 이메일·닉네임 중복, 이미 즐겨찾기, 같은 장소에 리뷰 두 번, 같은 장소에 대기 중인 제보 |
| 429 | 제보 하루 10건 초과 (`REPORT_002`), 정보 확인 하루 30곳 초과 (`PLACE_002`) |
| 413 | 사진 10MB 초과 |
| 502 | TourAPI 등 외부 API 오류 |
| 503 | 산책 지수: 기상청·에어코리아를 모두 받지 못함 (`WALK_001`) |

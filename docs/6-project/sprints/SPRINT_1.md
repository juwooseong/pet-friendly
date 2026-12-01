# Sprint 1 — 백엔드 기반 & 공공데이터 수집 (v1.0)

> 옛 `docs/TASKS.md`에서 Sprint 1 항목과 공공데이터 검증·적재 완료 기록을 옮긴 문서. 기록 속 파일 경로는 당시 기준이다. 전체 목차는 [ROADMAP.md](../ROADMAP.md).

## Sprint 1. Backend Core & Public Data Pipeline [COMPLETED]

### Feature 1.1 DB & Spatial Core
- [x] `TSK-INF-001` PostgreSQL 15 + PostGIS Docker Setup
- [x] `TSK-INF-002` Flyway DB Migration (`V1` ~ `V6`)
- [x] `TSK-BE-004` TourAPI Public Data Parser & Ingestion Batch (`@Scheduled`)
- [x] `TSK-BE-006` Place JPA Entity & Spatial Repository
- [x] `TSK-BE-007` QueryDSL Spatial Radius & Multi-Filter Query (Pageable)
- [x] `TSK-BE-008` Place Search REST Controller (`GET /api/v1/places/search`, `GET /api/v1/places/{id}`)

---


---

## Sprint 1 후속: 공공데이터 실검증·적재 완료 기록

### 2026-09-09 완료 기록: TourAPI(반려동물 동반여행 서비스) 클라이언트 실제 검증 (`TSK-DATA-002`)
- **실제 호출 결과 요약**: 로컬 프로필 시크릿(gitignored)으로 data.go.kr에 직접 HTTP 호출해 다음을 확인했다.
  - `B551011/KorPetTourService`(기존 `application.yml` 기본값, "2" 없음), `KorPetTourService1`, `PetTourService1/2`, `KorService1`(레거시), `detailPetTour1`/`detailPetTour2`/`areaBasedSyncList2` 오퍼레이션: 모두 `NO_OPENAPI_SERVICE_ERROR`(reasonCode 12) — 존재하지 않는 경로로 확인.
  - `B551011/KorPetTourService2` 하위 `areaBasedList2`/`locationBasedList2`/`detailCommon2`/`detailIntro2`/`detailImage2`/`searchKeyword2`: 전부 `SERVICE_KEY_IS_NOT_REGISTERED_ERROR`(reasonCode 30)로 응답 — 경로 자체는 유효하나(레거시/오오퍼레이션 오류와 다른 오류코드), 현재 로컬 키가 미승인/승인대기 상태로 추정(`TSK-DATA-004`로 기록). 동일 키로 무관한 `KorService2` 상품 호출 시에도 동일 오류가 발생해 인코딩 문제가 아님을 확인(Encoding/Decoding 키 양쪽 테스트).
  - 결과적으로 실제 아이템 payload(성공 응답)는 확보하지 못했다 — **반려동물 전용 8개 필드는 "여전히 확인 불가"(키 미승인)** 로 정직하게 기록하며, 이전에 "확인 필요"였던 상태에서 진전은 "표준 봉투 스키마 확정" 및 "게이트웨이 오류 스키마(별도 `OpenAPI_ServiceResponse` 루트) 실체 확인"까지다.
- **클라이언트 수정 내역**: `application.yml` 기본 `baseUrl`을 `KorPetTourService2`로 수정. `TourApiClient`의 하드코딩된 잘못된 오퍼레이션(`/detailPetTour1`, 실존하지 않음)을 확인된 유효 오퍼레이션(`/areaBasedList2`)으로 교체. data.go.kr이 정상 스키마(`response.header/body`)와 전혀 다른 루트 키(`OpenAPI_ServiceResponse.cmmMsgHeader`)의 게이트웨이 오류를 반환할 수 있음을 실제로 확인하고, 이를 파싱해 실제 오류코드/메시지를 노출하는 `TourApiErrorEnvelopeDto` 및 예외 처리 경로 추가(기존에는 이 경우 "Header Null"이라는 의미 없는 메시지만 던졌음). `TourApiPlaceItemDto`의 mapx/mapy를 `Double` 직접 매핑에서 안전 파싱 `String`(빈 문자열/숫자 아닌 값 대응, 페이지 전체 역직렬화 실패 방지)으로 변경.
- **테스트**: 신규 오프라인 테스트 10개 추가(DTO 역직렬화 4, 매퍼 좌표/체중 예외 케이스 3, 클라이언트 게이트웨이 오류 3) + 기존 10개 전부 유지. 실제 API 호출 통합 테스트(`TourApiClientRealApiIntegrationTest`)는 `-DrunTourApiIntegrationTest=true` 없이는 항상 스킵되도록 게이팅. 전체 백엔드 `./gradlew test`: **175개 중 174 통과, 1 스킵(의도된 게이팅), 실패/에러 0건**.
- **범위 외 확인**: DB 대량 적재/시드/마이그레이션은 수행하지 않았음(`TSK-DATA-003`+ 로 유지). `Place` 엔티티 필드 변경도 하지 않았음(현재 매핑 가능한 필드만으로 충분, 반려동물 전용 원본 코드를 저장할 컬럼이 필요한지는 `TSK-DATA-005` 해결 이후 재검토).

### 2026-09-09 완료 기록: TourAPI 로컬 프로필 서비스키 활용신청 상태 확인 (`TSK-DATA-004`)
- **점검 범위**: `Place` 엔티티/DB migration/대량 데이터 적재/프런트엔드/반려동물 필드 스키마 확정은 이번 작업 범위에서 명시적으로 제외. 서비스키 활용신청 상태와 API 키 전달 설정만 확인.
- **키 주입 방식 확인**: `TourApiClient`가 `@Value("${public-data.tour-api.service-key:test-service-key}")`로 주입받는 구조를 재확인. `application.yml`에는 플레이스홀더(`test-service-key`)만 있고, 실제 값은 `application-local.yml`(gitignored, Spring `local` 프로필에서만 로드)에만 존재 — 코드/문서 어디에도 실제 키 값 미기록.
- **API 호출 결과**: `GET /B551011/KorPetTourService2/areaBasedList2` (`numOfRows=1&pageNo=1&MobileOS=ETC&MobileApp=PetSpot&arrange=A&_type=json`) 총 2회(1차 최종 확인, 2차 재확인) 호출 → 매번 **HTTP 200, resultCode 0000, 실제 장소 데이터(부산 소재 장소 1건, contentid=2930927) 정상 반환**. `TSK-DATA-002`에서 발생했던 `SERVICE_KEY_IS_NOT_REGISTERED_ERROR`(reasonCode 30)는 더 이상 재현되지 않음.
- **활용신청 상태(포털 확인)**: data.go.kr 마이페이지 캡처로 "한국관광공사_반려동물_동반여행_서비스" 처리상태 = **승인**, 심의여부 = 자동승인, 활용기간 2026-09-09~2028-09-09 확인됨.
- **확인된 원인**: 서비스키 자체나 URL 인코딩/전달 방식의 문제가 아니라, `TSK-DATA-002` 수행 시점에 활용신청이 아직 **승인 처리 중**이었던 것으로 확정. 현재는 승인완료 상태로 정상 동작.
- **실제 응답 필드(이번에 확인된 것만)**: `contentid`, `contenttypeid`, `title`, `addr1`, `addr2`(빈 문자열), `tel`(빈 문자열), `mapx`, `mapy`, `firstimage`, `firstimage2`, `areacode`(빈 문자열), `sigungucode`(빈 문자열), `cat1`/`cat2`/`cat3`(빈 문자열), `modifiedtime`, `createdtime`, `cpyrhtDivCd`, `mlevel`, `zipcode`, `lDongRegnCd`, `lDongSignguCd`, `lclsSystm1`/`2`/`3`. **반려동물 전용 필드(`acmpyTypeCd` 등)는 이 응답에 전혀 존재하지 않음** — 다른 오퍼레이션(상세 등)에서 제공되는지는 미확인이며 `TSK-DATA-005`에서 별도 확인 필요(이번 작업에서 반려동물 필드 매핑은 확정하지 않음).
- **mapx/mapy 참고 확인**(범위 외, 부수적으로 관찰): `mapx="129.056805686045"`(경도), `mapy="35.1579550616706"`(위도)로 부산 지역 좌표와 일치 — `TSK-DATA-002`의 mapx=longitude/mapy=latitude 가정과 일치하는 정황.
- **fixture 저장**: 실제 성공 응답 원문을 `backend/src/test/resources/tourapi/success-area-based-list2-real-2026-09-09.json`에 저장(serviceKey 미포함). 기존 `success-area-based-list2-sample.json`(TSK-DATA-002 당시 가정치 샘플)은 그대로 유지 — 실물 데이터로 교체하는 것은 TSK-DATA-005 범위.
- **TSK-DATA-005 진행 가능 여부**: **가능** — 키는 정상 작동하므로 다음 단계에서 반려동물 전용 필드가 포함되는 오퍼레이션을 찾아 실제 스키마를 검증할 수 있음. 단, 이번 작업에서는 반려동물 필드 검증을 수행하지 않았으므로 `TSK-DATA-005`는 별도로 진행 필요.
- **테스트**: 코드 변경 없음(설정/구조 확인, fixture 추가, 총 2회 실제 API 호출만 수행) — 기존 백엔드 테스트 스위트에 영향 없음.

### 2026-11-19 완료 기록: 정책 배치 반영·전국 적재·장소 상세/탐색 개선 (`TSK-DATA-010`, `TSK-DATA-003-C`, `TSK-FE-008` 외)
- **정책 배치 반영 (`TSK-DATA-010`)**: 배치 1회 = 장소 목록(페이지마다 즉시 저장, 실패 페이지 건너뜀) + 정책 미조회 장소 최대 800곳 `detailPetTour2` 조회·해석·반영(`TourPetPolicySyncService`). 장소별 트랜잭션, 일일 한도 초과/서비스키 오류 시 즉시 중단, 연속 5회 실패 시 중단, 실패 장소는 다음 실행에서 재시도, 관리자 검증 값은 덮어쓰지 않음. Flyway V9(`pet_policy_detail`/`pet_policy_source`/`pet_policy_synced_at`). 즉시 1회 실행용 `TourDataBatchRunner`(`run-on-startup`, `exit-after-run`). 예약 실행은 계속 비활성.
- **전국 적재 실행 결과 (`TSK-DATA-003-C`)**: 9,630곳 적재, 정책 812곳 반영(크기 해석 30곳). 실행 중 Spring DevTools가 앱을 재시작해 배치가 두 번 돌면서 호출 약 900회가 중복되었다 → 일회성 실행 명령에 `--spring.devtools.restart.enabled=false` 필수로 명시.
- **TourAPI 클라이언트 버그 수정**: data.go.kr "Decoding" 형태 서비스키(`+`,`/`,`=` 포함)가 요청 URI 생성 단계에서 실패하던 문제(키 URL 인코딩), 통신 오류 메시지·로그에 서비스키가 노출되던 문제(마스킹, 원인 예외 미연결) 수정. `TSK-SEC-002`(키 재발급) 기록.
- **장소 상세 지연 적재 (ADR-010)**: 공공데이터 장소의 상세 화면을 처음 열 때 `detailCommon2`(소개·홈페이지·장소 유형) → `detailIntro2`(운영시간·주차·문의처·유모차·이용 요금) → `detailImage2`(사진 최대 10장) 조회 후 저장(Flyway V10 `detail_synced_at`, V11 `detail_info`/`gallery_images`). 실패해도 상세 조회는 정상 응답하고 다음 조회 때 재시도. 호출은 컨트롤러에서 조회 트랜잭션 밖에서 수행. HTML 조각은 평문으로 정리(`TourApiText`), 홈페이지·사진은 http/https만 저장.
- **카테고리·이미지 (ADR-011/012)**: 장소 유형(contentTypeId) 8종 전체 매핑(SHOPPING/CULTURE/FESTIVAL/COURSE 추가), 분류 이름은 cat3 코드 대신 유형 이름. 목록 적재 시 작은 썸네일(`firstimage2`)·이미지 공공누리 유형(`cpyrhtDivCd`) 저장(Flyway V11). 목록 재적재(97회 호출) 결과: ETC 8,663 → 0(쇼핑 8,639, 관광지·레포츠 830, 음식점·카페 70, 숙박 67, 문화시설 24), 이미지 유형 제3유형 8,922 / 제1유형 549 / 없음 159.
- **장소 탐색**: 리뷰 없는 장소 9천여 곳이 평점 0.0 동점이라 페이지끼리 장소가 겹치던 문제를 정렬 마지막 기준(`place.id`) 추가로 수정(실제 DB 10페이지 기준 중복 9건 → 0건), 페이지 이동 후 맨 위로 스크롤, 목록 카드 썸네일(지연 로딩, 실패 시 기본 아이콘)·분류 이름·출처 문구.
- **기타**: `TourApiPlaceItemDto` 추측 필드 제거, 정책 상세에 비치·구매·대여 품목 추가, 실제 데이터 적재 후 깨진 통합 테스트 격리(`TSK-QA-003`에서 근본 해결 예정).
- **실제 응답 fixture 추가**: `success-detail-image2-real-2026-11-19.json`(사진 4장, Type1).
- **검증**: 백엔드 275 tests(2 skip), 프런트엔드 131 tests, type-check/build 통과.

### 2026-11-19 완료 기록: TourAPI `detailPetTour2` 클라이언트·DTO·정책 파서 (`TSK-DATA-009`, ADR-009)
- **발견**: 공공 API 추가 검토 중 KorPetTourService2 오퍼레이션 목록에 "반려동물 동반여행 조회"(`detailPetTour2`)가 있음을 확인하고 승인된 키로 실제 호출(목록 1회 + 상세 10회 + 오류 확인 3회). 10곳 모두 정책 텍스트 반환 — `TSK-DATA-002`/`005`의 판정을 정정하고 ADR-009 작성.
- **구현**:
  - `TourApiPetTourItemDto`: 실제 필드명 기준 DTO(동반 구역, 동반 가능 동물, 필요 사항, 기타, 구비 시설 등).
  - `TourApiClient.fetchPetTourDetail(contentId)`: 정책 미등록(`items: ""`)은 `Optional.empty()`. 공통 HTTP 처리를 `fetchRaw()`로 분리.
  - **게이트웨이 오류 형식 추가 대응**: 루트에 `resultCode`/`resultMsg`만 있는 평평한 오류(예: `11 NO_MANDATORY_REQUEST_PARAMETERS_ERROR1(contentId)`)를 실제 사유와 함께 `PublicDataException`으로 변환(기존에는 "Header Null"로만 표시됨).
  - **보안 수정**: 목록 조회가 서비스키를 포함한 전체 URL을 INFO 로그로 남기던 문제 수정(`serviceKey=***`로 마스킹).
  - `TourApiPetPolicyParser` → `ParsedPetPolicy`: 동반 구역, 최대 체중, 허용 크기(10/20kg 경계), 최대 마릿수, 목줄·이동장·예방접종·맹견 입마개 필요 여부, 실내 출입 가능 여부 + 원문 보존. 근거 없는 항목은 `null`(ADR-007).
  - `TourApiPlaceItemDto`의 추측 필드 7개와 `TourApiPlaceMapper`의 체중 추출 로직 제거(`TSK-DATA-007` 해결). 목록 매핑 단계는 정책을 채우지 않는다.
- **fixture (serviceKey 미포함 자동 확인)**: `success-detail-pet-tour2-real-2026-11-19.json`(662268), `success-detail-pet-tour2-empty-real-2026-11-19.json`(2707444), `success-detail-pet-tour2-samples-real-2026-11-19.json`(10건), `error-flat-missing-content-id-real-2026-11-19.json`.
- **테스트**: `TourApiPetPolicyParserTest` 20건(실제 원문 10건 기대값 표 + 크기 표현 7건 + 보존/미확인/보조 필드), `TourApiClientPetTourDetailTest` 5건. 제거 필드를 참조하던 기존 테스트 3개 파일 정리. 전체 `./gradlew test`: 238 tests, 실패/에러 0건, 2 skip.
- **남은 작업**: Place 반영·적재(`TSK-DATA-010`), 전국 적재(`TSK-DATA-003-C`).

### 2026-09-14 완료 기록: TourAPI 반려동물 필드 실제 스키마 검증 (`TSK-DATA-005`)
- **범위**: 실제 API 오퍼레이션 호출을 통한 반려동물 전용 필드 스키마 검증만 수행. DB 대량 적재/Place 엔티티 변경/DB migration/프런트엔드/검색 API/지도 기능/Redis/Elasticsearch/AI 추천/전체 데이터 수집/배치 스케줄러/임의 반려동물 정책 데이터 생성은 전부 범위 밖으로 명시적으로 제외.
- **사용한 실제 데이터**: `TSK-DATA-004` fixture(`success-area-based-list2-real-2026-09-09.json`)의 `contentid=2930927`/`contenttypeid=38`(쇼핑, "가까운약국"). 추가로 `contenttypeid`별 필드명 차이를 교차 검증하기 위해 `areaBasedList2`(contentTypeId=32/숙박)에서 단건("가영당", `contentid=2707444`)을 추가로 조회해 총 2개 contentId로 확인. 대량 호출 없이 각 오퍼레이션당 단건씩만 호출.
- **호출 결과(전부 HTTP 200 / resultCode 0000 / resultMsg OK)**:
  1. `detailIntro2` (contentId=2930927, contentTypeId=38/쇼핑): 성공. 필드는 `saleitem`/`fairday`/`restroom`/`infocentershopping`/`parkingshopping`/`chkbabycarriageshopping`/`chkpetshopping`/`chkcreditcardshopping`/`opentime` 등. **반려동물 관련 필드는 `chkpetshopping` 하나뿐**(이 항목의 실제 값은 빈 문자열 — 미기재).
  2. `detailIntro2` (contentId=2707444, contentTypeId=32/숙박): 성공. 필드는 `roomcount`/`roomtype`/`checkintime`/`checkouttime`/`parkinglodging`/`pickup`/`barbecue` 등 숙박 전용 필드. **`chkpet`류 필드 자체가 없음** — 쇼핑 타입과 반려동물 필드 유무 자체가 다름(오퍼레이션 필드셋이 `contentTypeId`에 종속됨을 확인).
  3. `detailInfo2` (contentId=2930927, contentTypeId=38): 성공이지만 `items`가 빈 문자열("")이고 `totalCount=0` — 이 contentId에는 반복정보 자체가 없음(데이터 없음이지 반려동물 정보 부재 확정은 아님).
  4. `detailInfo2` (contentId=2707444, contentTypeId=32): 성공. 반복정보는 "객실별 상세"(`roomtitle`/`roomsize1`/`roomcount`/`roombasecount`/`roommaxcount`/요금/옵션 등) — 반려동물 관련 필드 없음.
  5. `detailCommon2` (contentId=2930927): `defaultYN`/`firstImageYN`/`areacodeYN`/`catcodeYN`/`addrinfoYN`/`mapinfoYN`/`overviewYN` 파라미터를 붙이면 `resultCode=10 INVALID_REQUEST_PARAMETER_ERROR(defaultYN)` — 이 서비스의 `detailCommon2`는 해당 옵션 파라미터를 지원하지 않음(공식 TourAPI4.0 공통 문서와 다른 부분). 파라미터 없이 재호출하여 성공. 필드는 `contentid`/`contenttypeid`/`title`/`addr1`/`addr2`/`tel`/`homepage`/`firstimage`/`firstimage2`/`areacode`/`sigungucode`/`cat1~3`/`mapx`/`mapy`/`overview`/`modifiedtime`/`createdtime` 등 — `areaBasedList2`와 겹치는 필드 다수(특히 `mapx`/`mapy`/`addr1`/`title`은 완전히 동일한 값으로 중복). 반려동물 필드 없음. `overview`(자유 텍스트)에도 반려동물 관련 언급 없음(2건 모두 확인).
- **좌표 검증**: `detailCommon2`의 `mapx="129.056805686045"`, `mapy="35.1579550616706"`는 `Double.parseDouble`로 정상 변환되며, `areaBasedList2` fixture의 동일 contentId 값과 완전히 일치 — `mapx=경도/mapy=위도` 가정이 실제로 확인됨. 좌표가 빈 문자열인 항목(기존 `success-area-based-list2-sample.json`의 가정 케이스)에 대한 안전 파싱 필요성도 여전히 유효 — 현재 `TourApiPlaceItemDto`의 String 기반 안전 파싱 구조는 **유지**.
- **Place 필드 매핑 가능성 판정**:
  - `maxWeightLimitKg`: **D (판단 불가/사실상 C)** — 확인된 4개 오퍼레이션 어디에도 체중 제한 관련 필드 없음.
  - `allowedSizes`: **D** — 크기 관련 필드 없음.
  - `isIndoorAllowed`/`isOutdoorAllowed`: **D** — 실내/실외 관련 필드 없음.
  - `hasOffLeashZone`: **D** — 오프리쉬 관련 필드 없음.
  - 참고로 `chkpetshopping`(쇼핑 타입 한정, "반려동물 동반 가능 여부"로 추정되나 Y/N 코드 정의가 공식 문서로 확인되지 않았고 관찰된 값도 빈 문자열이라 **B로도 판정하지 않음** — 이 필드 하나만으로는 어떤 Place 필드도 채울 수 없음).
- **기존 추측 필드 처리**: 삭제하지 않고 `TourApiPlaceItemDto` 클래스 상단 Javadoc에 검증 결과를 기록만 함(각 필드 "실제 응답 미존재"로 명시). 코드/Entity 변경은 이번 작업 범위 밖이라 보류 — 제거는 별도 후속 작업(`TSK-DATA-007`, 아래 백로그) 필요.
- **fixture 저장**(전부 serviceKey 미포함, `backend/src/test/resources/tourapi/`):
  - `success-detail-intro2-real-2026-09-14.json` (쇼핑)
  - `success-detail-intro2-lodging-real-2026-09-14.json` (숙박, 교차 검증용)
  - `success-detail-info2-real-2026-09-14.json` (쇼핑, 반복정보 없음 케이스)
  - `success-detail-info2-lodging-real-2026-09-14.json` (숙박, 객실 반복정보)
  - `success-detail-common2-real-2026-09-14.json` (쇼핑)
- **테스트**: 신규 오프라인 테스트 클래스 `TourApiDetailOperationsRealSchemaTest`(5개, JsonNode 기반으로 실제 필드 존재/부재 및 mapx/mapy 파싱 검증) 추가. 실제 API 호출 통합 테스트는 기존 `TourApiClientRealApiIntegrationTest` 패턴(`-DrunTourApiIntegrationTest=true` 없이는 항상 스킵)을 그대로 유지, 신규 통합 테스트는 추가하지 않음(이번 검증은 1회성 수동 호출로 충분). 전체 `./gradlew test` 통과(실패/에러 0건).
- **완료 조건 질문 답변**:
  1. 반려동물 동반 여부 제공 오퍼레이션: `detailIntro2` (단, `contentTypeId=38`/쇼핑에서만 확인됨, 32/숙박에는 없음 — 전체 `contentTypeId`에 대한 일반화는 **확인 불가**).
  2. 실제 필드명: `chkpetshopping` (쇼핑 타입 한정).
  3. 값의 형태: 문자열, 관찰된 샘플은 빈 문자열(미기재) — Y/N 등 구체적 코드 정의는 **확인 불가**(공식 문서 미대조, 값 있는 샘플 미확보).
  4. 반려동물 크기 정보: **없음**(확인된 4개 오퍼레이션 기준).
  5. 체중 제한 정보: **없음**.
  6. 목줄/이동장 정보: **없음**.
  7. 실내/실외 정보: **없음**.
  8. 오프리쉬 정보: **없음**.
  9. `acmpyTypeCd` 등 추측 필드 실제 존재 여부: **미존재로 확인됨**(7개 필드 전부).
  10. `mapx`/`mapy`가 실제로 longitude/latitude인가: **예, 확인됨**(`detailCommon2` 실제 값이 `areaBasedList2`와 일치하고 부산 실좌표와 부합).
  11. 현재 Place의 각 반려동물 필드를 TourAPI만으로 채울 수 있는가: **아니오** — 확인된 오퍼레이션 범위 내에서는 어떤 필드도 신뢰성 있게 채울 수 없음(별도 데이터 소스 필요, 판정 C).
- **후속 백로그**: `TSK-DATA-007`(아래, 이번 정리로 번호 조정 — `TSK-DATA-006`은 "Source of Truth/보강 전략 설계" 작업이 별도로 배정되어 필드 정리 작업을 `007`로 이관) — 미존재 확인된 추측 필드 제거 및 `TourApiPlaceMapper`의 관련 로직(정규식 추출 등) 재검토.

- [x] `TSK-DATA-006` [P1] PetSpot 반려동물 정책 데이터의 Source of Truth 및 보강 전략 설계 (2026-09-14 완료, 아래 "완료 기록" 참조)
  - **결론**: TourAPI = 장소 기본정보 Source of Truth, PetSpot(운영자 검증/관리자 입력) = 반려동물 정책 데이터 Source of Truth로 분리. `null`(미검증)/`false`(근거 있는 불가)/`true`(근거 있는 가능) 3단계 원칙을 채택하되, 현재 `TourApiPlaceMapper`와 `Place` 생성자가 이 원칙을 위반(정책 필드에 근거 없는 기본값을 채움)하고 있음을 발견 — 수정은 `TSK-DATA-008`로 이관. `PASS`/`WARN`/`DENY` 판정에서 정책 필드가 하나라도 `null`이면 보수적으로 `WARN` 처리하는 원칙 수립. `TSK-DATA-003`(초기 적재) 전략은 "TourAPI 기본정보 우선 적재 + 정책은 `null`로 유지 + `WARN` 노출"을 권장(단 `TSK-DATA-008` 선행 필요). 상세는 `docs/DECISIONS.md`의 **ADR-007** 참조.
  - **범위**: 설계/문서화만 수행. Entity/migration/대량 적재/배치/Frontend/PASS-WARN-DENY 실제 구현/AI/Redis/Elasticsearch는 전부 범위 밖으로 제외.

- [x] `TSK-DATA-007` [P2] TourAPI 미존재 확인된 반려동물 추측 필드 정리 (`TSK-DATA-005`에서 식별, 2026-09-14) — **해결 (2026-11-19, `TSK-DATA-009`)**: 필드는 "미존재"가 아니라 `detailPetTour2`의 필드였다. 삭제 대신 `TourApiPetTourItemDto`(실제 필드명)로 이동하고, `TourApiPlaceItemDto`/`TourApiPlaceMapper`에서는 제거했다.
  - **배경**: `TSK-DATA-005`에서 `TourApiPlaceItemDto`의 `acmpyTypeCd`/`claAcmpyInfo`/`relaAcmpyInfo`/`relaPosbleFclty`/`relaRqustFclty`/`etcAcmpyInfo`/`acmpyPsblCpam` 7개 필드가 `areaBasedList2`/`detailIntro2`/`detailInfo2`/`detailCommon2` 어디에도 존재하지 않음이 실제 응답으로 확인되었다. 범위 제한(Entity/매핑 로직 변경 금지)으로 이번 작업에서는 문서화만 하고 코드는 그대로 두었다.
  - **DoD**: 위 7개 필드 및 이를 참조하는 `TourApiPlaceMapper`의 정규식 추출 로직(체중 등)을 제거하거나, PetSpot 자체 정책 데이터로 대체할 별도 소스가 결정되면 그에 맞게 교체. `success-area-based-list2-sample.json`(가정치 샘플, `acmpyTypeCd="PET002"` 등 포함)도 실물 스키마와 맞지 않으므로 함께 정리 검토.

- [x] `TSK-DATA-008` [P1] `TourApiPlaceMapper`/`Place` 생성자의 반려동물 정책 필드 근거 없는 기본값 채움 제거 (2026-09-14 완료, 아래 "완료 기록" 참조)
  - **결론**: `Place` 생성자의 null→기본값 자동 치환 로직(`allowedSizes`→전체 크기, `isIndoorAllowed`/`isOutdoorAllowed`→`true`, `hasOffLeashZone`→`false`)과 `TourApiPlaceMapper`의 하드코딩(`isIndoorAllowed(true)`/`isOutdoorAllowed(true)`/`hasOffLeashZone(false)`)을 모두 제거해 `maxWeightLimitKg`와 동일하게 null을 그대로 유지하도록 수정. `PlaceSearchSizeAndDistanceIntegrationTest`의 암묵적 기본값 의존 테스트 케이스를 명시적 값 지정으로 수정하고, null 정책 필드가 저장/조회/크기필터 검색에서 예외 없이 동작함(단, 근거 없는 장소는 크기 필터에서 자동 제외됨)을 검증하는 테스트를 추가. 전체 `./gradlew test`: **183개 중 182 통과, 1 스킵(의도된 게이팅), 실패/에러 0건**. 상세는 아래 완료 기록 참조.

- [x] `TSK-DATA-003-A` [P0] TourAPI 초기 데이터 적재 최소 파이프라인 구축(최대 5건) (2026-09-14 완료, 아래 "완료 기록" 참조)
  - **결론**: 기존 `TourDataCollectorService.collectPage()`/`saveCollectedPlaces()` + `TourApiPlaceMapper`/`PlaceRepository.findByPublicDataId()` 기반 중복 방지 파이프라인을 신규 코드 추가 없이 그대로 재사용해, `areaBasedList2`(numOfRows=5) 실제 데이터가 로컬 PostgreSQL/PostGIS `places` 테이블에 정상 저장됨을 실제 DB 기반 테스트로 검증했다. 장소 기본정보는 정상 저장되고, 반려동물 정책 5개 필드는 전부 `null`로 저장됨(TSK-DATA-008 원칙 실제 적용 확인)을 확인했다. 동일 배치 재실행 시 `publicDataId` 기준으로 중복 생성 없이 업데이트 처리됨을 확인했다. **구조적 제약 발견**: `Place.latitude`/`longitude`/`location`은 DB `NOT NULL` 컬럼이라 좌표를 문자 그대로 `null`로 저장할 수 없어, 좌표 누락/파싱 실패 시 기존 TSK-DATA-002 정책대로 `0.0`/`0.0`(Null Island)로 대체 저장된다 — migration 없이는 해소 불가하므로 이번 범위에서는 그대로 두고 백로그로 기록. 상세는 아래 완료 기록 참조.
  - **범위**: 전국/대량 적재, 스케줄러 자동 실행, Redis/Elasticsearch/Docker/AWS/Frontend 변경 없음. 최대 5건만 대상.

- [x] `TSK-DATA-003-B` [P0] 좌표 결측 장소의 초기 적재 정책 결정 및 최소 구현 (2026-09-14 완료, 아래 "완료 기록" 참조)
  - **결론**: `TSK-DATA-003-A`에서 발견된 "좌표 결측 시 0.0/0.0(Null Island) 대체 저장" 구조적 문제에 대해, **전략 B(좌표 없는 장소는 Place 적재 자체에서 제외)** 를 채택했다. `Place.latitude`/`longitude`/`location`은 DB `NOT NULL`을 그대로 유지(migration 없음), `TourApiPlaceMapper.toEntity()`는 좌표를 파싱할 수 없으면 `null`을 반환하도록 수정, `TourDataCollectorService.saveCollectedPlaces()`는 `contentId` 결측과 동일하게 이 경우를 스킵하도록 수정. 기존 검색/지도 API는 전혀 변경하지 않았다(항상 좌표가 유효하다는 기존 불변식 유지). 상세 근거는 `docs/DECISIONS.md`의 **ADR-008** 참조.
  - **범위**: 전국 대량 적재 없음, migration 없음, Frontend 변경 없음, 불필요한 Entity/DB 구조 변경 없음.

### 2026-09-14 완료 기록: TourAPI Place Mapper 반려동물 정책 근거 없는 기본값 제거 (`TSK-DATA-008`)
- **범위**: `TSK-DATA-006`(ADR-007)에서 결정한 "정책 정보가 없으면 null로 유지한다" 원칙을 코드에 반영. DB migration/Place Entity 구조 변경/PetPolicy Entity 신설/Frontend 변경/PASS-WARN-DENY 엔진 구현/관리자 화면/사용자 제보/AI/TourAPI 대량 호출/초기 데이터 적재/배치 스케줄러/Redis/Elasticsearch는 전부 범위 밖으로 제외.

- **1) 발견된 버그(수정 전 실제 코드 확인 결과)**:
  - `TourApiPlaceMapper.toEntity()`(수정 전): `.isIndoorAllowed(true)`, `.isOutdoorAllowed(true)`, `.hasOffLeashZone(false)`를 TourAPI 응답 근거 없이 상수로 하드코딩하고 있었다. `allowedSizes`는 아예 설정하지 않아 `Place` 생성자의 기본값 치환에 의존하고 있었다.
  - `Place`의 `@Builder` 생성자(수정 전, `Place.java:126-129`): `allowedSizes`/`isIndoorAllowed`/`isOutdoorAllowed`/`hasOffLeashZone`에 `null`이 들어오면 각각 `["SMALL","MEDIUM","LARGE"]`(전체 허용)/`true`/`true`/`false`로 **자동 치환**하고 있었다(`maxWeightLimitKg`만 유일하게 `null`을 그대로 유지). 이는 `Place.builder()`를 호출하는 **모든** 코드 경로(매퍼뿐 아니라 테스트의 수동 생성 등)에 공통 적용되는 구조적 문제였다.
  - 즉 근거는 `TourApiPlaceMapper`(호출 시점의 하드코딩)와 `Place` Entity 생성자(구조적 기본값 치환) 양쪽에 있었다 — 매퍼만 고쳐서는 `allowedSizes` 등이 여전히 생성자에서 전체 허용으로 치환되므로, Entity 생성자 수정이 불가피했다(사전에 최소 수정 필요성 확인 후 진행).

- **2) 수정 내용**:
  - `Place.java`: 생성자에서 `allowedSizes`/`isIndoorAllowed`/`isOutdoorAllowed`/`hasOffLeashZone`의 null→기본값 치환 로직(및 이제 쓰이지 않는 `DEFAULT_ALLOWED_SIZES` 상수)을 제거하고, `maxWeightLimitKg`와 동일하게 입력값을 그대로 유지하도록 변경. 각 필드에 ADR-007 NULL 정책(`null`=미검증/`false`=근거 있는 불가/`true`=근거 있는 가능)을 명시한 Javadoc 추가. `rating`(기본 5.0)/`reviewCount`(기본 0) 등 정책과 무관한 필드의 기본값 로직은 그대로 유지(범위 밖).
  - `TourApiPlaceMapper.java`: `.isIndoorAllowed(true)`/`.isOutdoorAllowed(true)`/`.hasOffLeashZone(false)` 3줄을 제거(그대로 두면 `null`이 유지됨). `allowedSizes`는 원래도 설정하지 않았으므로 변경 없음(이제는 생성자가 이를 그대로 `null`로 유지).
  - `TourApiPlaceItemDto.java`: 변경 없음(범위 밖, `TSK-DATA-007`에서 처리 예정).

- **3) Entity가 null을 안전하게 지원하는지 확인 결과**:
  - DB 컬럼(`V1__init_schema.sql`): `allowed_sizes`/`is_indoor_allowed`/`is_outdoor_allowed`/`has_off_leash_zone`/`max_weight_limit_kg` 전부 `NOT NULL` 제약이 없어 DB 레벨에서는 원래도 null 저장이 가능했다(컬럼 `DEFAULT` 값은 INSERT 시 애플리케이션이 항상 값을 채워 보내므로 실질적으로 트리거되지 않음).
  - **실제 문제는 DB가 아니라 애플리케이션(Java) 계층**이었다 — `Place` 생성자가 DB에 도달하기도 전에 `null`을 기본값으로 치환하고 있었다. 이번 수정으로 이 계층의 치환 로직을 제거해, DB의 nullable 설정이 실제로 의미를 갖게 되었다.
  - `QueryDSL`/JPA(Hibernate `@JdbcTypeCode(SqlTypes.JSON)` 포함) 계층은 `null` 저장/조회에 별도 수정 없이 정상 동작함을 `PlaceSearchSizeAndDistanceIntegrationTest`의 신규 테스트(실제 PostgreSQL 대상)로 확인했다.

- **4) 기존 기능 영향 확인**:
  - Place search/detail: `PlaceSearchResponseDto`/`QPlaceSearchResponseDto`는 원래부터 `null` 값을 그대로 전달하는 단순 Projection이라 수정 불필요. `PlaceRepositoryImpl.sizeCategoryAllowed()`는 PostgreSQL `jsonb_exists(NULL, text)`가 `NULL`을 반환하는 특성상, `allowedSizes`가 `null`인 장소는 **크기 필터 검색에서 자동으로 제외**된다(예외 없이 안전하게 동작, 단 검색 결과에서 빠짐 — 신규 테스트로 실증). `maxWeightGte()`는 기존부터 `maxWeightLimitKg IS NULL OR maxWeightLimitKg >= 펫체중` 조건이라 `null`을 "제한 없음"으로 허용하는 기존 동작 그대로 유지(이번 작업이 변경한 범위 아님, 검색 API 로직 변경은 범위 밖).
  - Favorite/Review/My Page: 정책 필드를 참조하는 코드가 없음을 grep으로 확인(`getAllowedSizes`/`getIsIndoorAllowed`/`getIsOutdoorAllowed`/`getHasOffLeashZone` 등 프로덕션 코드 내 참조는 `Place`/`TourApiPlaceMapper`/`PlaceSearchResponseDto`/`PlaceRepositoryImpl` 외에는 없음) — 영향 없음.
  - `TourDataCollectorService`/`TourDataBatch`: 정책 필드를 직접 참조하지 않고 `TourApiPlaceMapper.toEntity()` 결과를 그대로 저장/갱신할 뿐이라 영향 없음(`TourDataCollectorServicePersistenceTest`는 매퍼를 Mock으로 대체하므로 이번 변경과 무관하게 통과).
  - `Boolean.TRUE`/`Boolean.FALSE`/`requireNonNullElse`/`getOrDefault`/전체 크기 허용 관련 패턴을 `domain/place`, `infrastructure/publicdata`, `application/place` 전역에 grep했으나 이번 버그와 관련된 추가 발견 없음(범위 외 리팩터링은 하지 않음).

- **5) 테스트**:
  - `TourApiPlaceMapperTest`에 2개 추가: ① TourAPI 기본 장소 데이터만 있는 DTO → `maxWeightLimitKg`/`allowedSizes`/`isIndoorAllowed`/`isOutdoorAllowed`/`hasOffLeashZone` 전부 `null` 검증(기존 필드 매핑은 정상 유지되는지도 함께 검증). ② 정책 정보 없는 응답에서 `allowedSizes` 등에 임의 기본값이 자동 생성되지 않는지 별도 검증. 기존 3개 테스트(좌표/체중 관련)는 이번 변경과 무관해 그대로 통과.
  - `PlaceSearchSizeAndDistanceIntegrationTest`: 기존 "전체 견종 동반 가능 카페" 테스트 케이스가 `allowedSizes` 미지정 시의 암묵적 기본값(전체 허용)에 의존하고 있어, 이제 명시적으로 `List.of("SMALL","MEDIUM","LARGE")`를 지정하도록 수정(테스트 의도— "실제로 전체 크기가 확인된 장소"— 자체는 그대로 유지, 암묵적 의존만 제거). 신규 테스트 1개 추가: 정책 필드가 전부 `null`인 장소를 실제 PostgreSQL에 저장 → 저장/상세조회가 예외 없이 성공하고 `null`이 유지되는지, 크기 필터 검색에서는 근거 없음으로 제외되는지 검증.
  - `TourDataCollectorServicePersistenceTest`/`TourDataBatchTest`: 매퍼를 Mock으로 사용하거나 정책 필드를 다루지 않아 기존 테스트 그대로 통과(수정 불필요, 확인만 함).
  - 실제 API 키는 이번 작업에서 호출/로그/테스트/문서 어디에도 사용하지 않음(순수 코드 수정 + 기존 fixture 기반 오프라인 테스트만 사용).
  - 전체 `./gradlew test` 결과: **183 tests, 0 failures, 0 errors, 1 skipped**(의도된 게이팅 — `TourApiClientRealApiIntegrationTest`).

- **6) 대량 데이터 적재 전에 이 수정이 필요했던 이유**: `TSK-DATA-003`(초기 대량 적재)을 이 수정 없이 진행했다면, TourAPI에서 실제로 확인된 적 없는 "실내 가능/실외 가능/오프리쉬 불가/전체 크기 허용"이 모든 신규 장소에 사실처럼 저장되어, 반려동물 동반 불가 장소에서도 `PASS`로 오판되어 방문 거절 사고로 이어질 수 있었다(`docs/PRODUCT.md`의 핵심 제품 가치와 정면 상충). 이번 수정으로 정책 데이터가 없는 장소는 이제 정직하게 `null`(미검증)로 저장되며, `TSK-DATA-003` 착수의 선행 조건이 충족되었다.

### 2026-09-14 완료 기록: TourAPI 초기 데이터 적재 최소 파이프라인 구축 (`TSK-DATA-003-A`)
- **범위**: 전국 대량 적재/수천만 건 적재/전체 지역 반복 호출/스케줄러 자동 실행/매일 실행/Redis/Elasticsearch/Docker/AWS/Frontend는 전부 범위 밖으로 제외. 최대 5건만 대상으로 하는 최소 파이프라인 검증.

- **1) API 호출 방식**: `KorPetTourService2/areaBasedList2`, `numOfRows=5`, `pageNo=1`, `MobileOS=ETC`, `MobileApp=PetSpot`, `arrange=A`, `_type=json` — 기존 `TourApiClient.fetchPetPlaces(numOfRows, pageNo)`/`TourDataCollectorService.collectPage(5, 1)`를 신규 코드 없이 그대로 재사용(`collectAllPlaces()`는 `totalCount` 전체를 순회하므로 사용하지 않음 — `areaBasedList2`의 실제 `totalCount`는 9,683건이라 잘못 사용하면 대량 호출로 이어질 위험이 있어 의도적으로 배제).

- **2) DB 저장 결과(실제 로컬 PostgreSQL/PostGIS, TSK-DATA-005 fixture 기반)**: `publicDataId`/`name`/`category`/`categoryName`/`address`/`longitude`/`latitude`/`phone`/`imageUrl`/`createdAt`/`updatedAt` 전부 정상 저장 확인(`TourDataInitialIngestionPipelineTest`). 실제 API를 호출하는 opt-in 통합 테스트(`TourDataInitialIngestionRealApiIntegrationTest`, 기본 스킵)도 동일한 검증을 실제 5건 데이터로 수행하도록 추가(로컬 승인 키 필요, `@Transactional` 자동 롤백으로 DB에 데이터가 남지 않음).

- **3) 반려동물 정책 null 정책 검증**: `TSK-DATA-008`에서 수정한 `TourApiPlaceMapper`/`Place` 생성자가 실제 파이프라인 전체 경로(수집→매핑→저장→DB 재조회)에서도 정상 작동함을 확인 — `maxWeightLimitKg`/`allowedSizes`/`isIndoorAllowed`/`isOutdoorAllowed`/`hasOffLeashZone` 전부 DB 저장 후에도 `null`로 남아 있음을 실제 DB 재조회로 검증(단위 테스트가 아니라 실제 JPA/Hibernate 영속화 경로까지 확인한 것이 이번 작업의 핵심 가치). "전체 크기 허용"/`indoor=true`/`outdoor=true`/`offLeash=false` 같은 근거 없는 기본값이 전혀 생성되지 않음을 확인.

- **4) 중복 처리 방식**: 새로운 upsert 시스템을 만들지 않고, 기존에 이미 구현되어 있던 `PlaceRepository.findByPublicDataId()` 기반 방식(신규면 `save()`, 기존이면 `Place.updateDetails()`로 기본정보만 갱신 — 정책 필드는 건드리지 않음, ADR-007 6번 원칙과 이미 일치)을 그대로 재사용. 동일 5건을 두 번 적재해도 `placeRepository.count()`가 첫 실행 이후 변하지 않음을 실제 DB로 검증(`TourDataInitialIngestionPipelineTest#sameBatch_ProcessedTwice_DoesNotDuplicate`).

- **5) 잘못된 데이터 처리**:
  - `contentid` 없음/공백: 기존 `saveCollectedPlaces()`의 `continue` 스킵 로직이 그대로 작동, 해당 항목만 제외되고 나머지는 정상 처리됨을 검증.
  - `mapx`/`mapy` 빈 문자열 또는 파싱 불가: 기존 TSK-DATA-002 안전 파싱 정책(`TourApiPlaceItemDto.getLongitude()/getLatitude()`가 예외 없이 `null` 반환)이 그대로 작동해 배치 전체가 깨지지 않음을 확인.
  - **구조적 제약(신규 발견, 이번 범위에서 해결하지 않음, `TSK-DATA-003-B`에서 해결됨)**: `Place.latitude`/`longitude`/`location` 컬럼은 `V1__init_schema.sql`에서 `NOT NULL`로 정의되어 있어, `TourApiPlaceMapper.toEntity()`는 좌표가 없으면 이 문제를 피하기 위해 `0.0`/`0.0`으로 대체해 저장한다(TSK-DATA-002 때부터 존재하던 기존 동작). 이번 작업이 요구한 "좌표가 없으면 null"은 이 NOT NULL 제약 때문에 **DB migration 없이는 문자 그대로 만족시킬 수 없다** — 이번 범위(migration 금지)에서는 기존 동작을 유지하고 구조적 한계로 기록만 한다(`0.0/0.0`은 임의의 서울 좌표 등 그럴듯한 값은 아니지만 엄밀한 null도 아님). 후속 백로그로 `TSK-DATA-003-B`에 이관 — `TSK-DATA-003-B`에서 migration 없이 "좌표 없는 장소는 적재 제외"로 해결됨(ADR-008).

- **6) 테스트**: 신규 오프라인 테스트 클래스 `TourDataInitialIngestionPipelineTest`(4개, `@SpringBootTest`+`@Transactional`, `TourApiClient`만 Mock 처리하고 나머지는 실제 Spring Bean/실제 로컬 PostgreSQL 사용) — ① 실제 fixture 전체 파이프라인 성공 + 정책 5개 필드 null 검증, ② 동일 배치 재실행 시 미중복 검증, ③ 좌표 결측/파싱 실패 혼재 시 배치 전체가 깨지지 않는지 검증, ④ contentId 없는/공백인 항목이 스킵되고 나머지는 정상 처리되는지 검증. 신규 opt-in 실통합 테스트 `TourDataInitialIngestionRealApiIntegrationTest`(기본 스킵, `-DrunTourApiIntegrationTest=true` 필요) 추가. 전체 `./gradlew test`: **188 tests, 0 failures, 0 errors, 2 skipped**(둘 다 의도된 게이팅 — 기존 `TourApiClientRealApiIntegrationTest` + 신규 테스트). 실제 API 키는 로그/코드/fixture/문서 어디에도 기록하지 않음.

- **후속 백로그**:
  - `TSK-DATA-003-B`(2026-09-14 완료, 아래 참조): 좌표 결측 장소 처리 정책 결정 및 최소 구현.
  - `TSK-DATA-003-C`: 이번에 검증된 최소 파이프라인을 기반으로 한 실제 대량/전국 초기 적재(지역별 반복 호출, 배치 스케줄러 활성화 여부, 속도 제한 대응 등 별도 설계 필요). `TSK-DATA-003-B` 완료 이전에는 착수하지 않는다.

### 2026-09-14 완료 기록: 좌표 결측 장소의 초기 적재 정책 결정 및 최소 구현 (`TSK-DATA-003-B`)
- **범위**: 전국 대량 적재 없음, DB migration 없음, Frontend 변경 없음, 불필요한 Entity/DB 구조 변경 없음. 정책 결정과 최소 구현만 수행.

- **1) 현재 구조 확인 결과**: `Place.latitude`(`NOT NULL, NUMERIC(10,7)`)/`longitude`(`NOT NULL, NUMERIC(10,7)`)/`location`(`NOT NULL, GEOMETRY(Point,4326)`) 3개 컬럼 모두 `V1__init_schema.sql`에서 `NOT NULL`로 정의되어 있음을 재확인. `TourApiPlaceMapper.toEntity()`(수정 전)는 `dto.getLongitude() != null ? dto.getLongitude() : 0.0`(latitude도 동일)으로 좌표 결측 시 `0.0`/`0.0`(기니만 인근 "Null Island")을 대체 저장하고 있었다 — TSK-DATA-002 때부터 존재하던 기존 동작. `PlaceRepositoryImpl`(검색 QueryDSL)과 `PlaceSearchResponseDto`는 좌표가 항상 유효한 값이라는 전제로 작성되어 있어(`ST_DWithin`/`ST_Distance` 등), `null` 좌표를 지원하려면 이 전반을 재검토해야 하는 구조임을 확인.

- **2) 정책 후보 비교 및 결정**: 전략 A(nullable migration 후 좌표 `null` 허용) vs 전략 B(좌표 없는 장소는 Place 적재 자체에서 제외)를 제품 목적/검색 API/지도/거리순 정렬/데이터 보존/향후 좌표 보강/구현 복잡도 기준으로 비교했다. **전략 B를 채택**했다 — 근거: (1) 실제 확인된 `areaBasedList2` 응답은 거의 항상 유효한 좌표를 포함해 결측이 예외적 케이스이므로 검색/지도 전반의 null-safety 재검토 비용이 정당화되지 않음, (2) PetSpot은 위치 기반 매칭이 핵심 가치라 위치 모르는 장소는 서비스 목적에 부합하지 않음, (3) migration 없이 기존 검색/지도 불변식을 그대로 유지할 수 있어 이번 작업의 범위 제한과 일치. 상세 비교표는 `docs/DECISIONS.md`의 **ADR-008** 참조.

- **3) 0.0 fallback 제거**: `TourApiPlaceMapper.toEntity()`에서 좌표 대체 로직을 제거하고, `longitude`/`latitude` 중 하나라도 `null`이면(파싱 실패/빈 문자열 포함) `dto == null`일 때와 동일하게 메서드 전체가 `null`을 반환하도록 변경 — 임의의 좌표를 만들어내지 않는다.

- **4) 적재 스킵 구현**: `TourDataCollectorService.saveCollectedPlaces()`에 `tourApiPlaceMapper.toEntity(dto)`가 `null`을 반환하는 경우(좌표 결측/파싱 실패) `contentId` 결측과 동일하게 해당 항목만 건너뛰고(`skippedCount`로 로그, 반환값 `int[]`의 신규/업데이트 카운트에는 포함되지 않음) 나머지 배치는 계속 진행하도록 수정. 신규 upsert 시스템/큐/재시도 로직은 만들지 않았다(범위 제한 준수) — 좌표가 나중에 보강되면 기존 `publicDataId` 기반 upsert를 재실행하는 것만으로 자동 반영됨.

- **5) 검색/지도 영향 확인**: `PlaceRepositoryImpl`/`PlaceSearchResponseDto`/QueryDSL 쿼리는 전혀 수정하지 않았다 — 좌표 없는 장소가 애초에 DB에 존재하지 않으므로 기존 "좌표는 항상 유효하다" 불변식이 그대로 유지된다. `(0,0)` 근방 반경 검색으로도 좌표 결측 장소가 결과에 나타나지 않음을 테스트로 확인.

- **6) 테스트**: `TourApiPlaceMapperTest`의 기존 `toEntity_BlankCoordinates_DefaultsToZero`/`toEntity_MalformedCoordinates_DefaultsToZero`를 `..._ReturnsNull`로 교체(0.0 기대값 → `null` 반환 기대값), 좌표를 지정하지 않았던 기존 정책/체중 테스트 2개에 유효 좌표를 추가(그렇지 않으면 매퍼가 이제 전체를 `null` 반환하므로). `TourDataInitialIngestionPipelineTest`의 기존 `mixedBatch_...` 테스트를 "좌표 결측 2건은 스킵되고 정상 좌표 1건만 저장됨" + "(0,0) 근방 검색에도 나타나지 않음"으로 갱신. 전체 `./gradlew test`: **188 tests, 0 failures, 0 errors, 2 skipped**(변경 없음 — 테스트를 교체했을 뿐 순증감 없음).

- **7) 최종 정리(문서화 필수 항목)**:
  - 좌표 결측 정책: **전략 B — 좌표 없는 장소는 Place에 저장하지 않음(적재 제외)**.
  - 0.0 fallback: **제거됨**.
  - 좌표 없는 장소의 DB 저장 여부: **저장 안 함**(장소 기본정보 자체가 DB에 남지 않음).
  - 지도 검색 처리 방식: **변경 없음**(좌표 없는 장소가 존재할 수 없으므로 별도 처리 불필요).
  - 거리순 검색 처리 방식: **변경 없음**(동일 이유).
  - 향후 좌표 보강 가능성: TourAPI/PetSpot이 이후 좌표를 확보하면 기존 배치 재실행(`publicDataId` upsert)만으로 자동 반영. 스킵된 장소를 별도로 추적할지는 결정 필요로 남김(현재는 로그로만 확인 가능).


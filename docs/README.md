# 문서 안내

PetSpot 문서는 두 종류로 나뉜다.

- **상시 문서** (1~5): "지금 시스템이 어떤가". 버전을 마감할 때 최신으로 고친다.
- **기록 문서** (6~7): "언제 무엇을 했나". 지난 기록은 고치지 않는다.

---

## 1-product — 기획
| 문서 | 내용 |
|---|---|
| [PRODUCT.md](1-product/PRODUCT.md) | 비전, 사용자, 사용자 이야기와 구현 상태, 처음 기획에서 바뀐 점 |
| [SCREENS.md](1-product/SCREENS.md) | 화면 목록과 기능 |
| [BRAND.md](1-product/BRAND.md) | 브랜드 메시지, 캐릭터(콩이·나비), 색, 로고, 문구 톤, 그림 규칙 |

## 2-architecture — 설계
| 문서 | 내용 |
|---|---|
| [ARCHITECTURE.md](2-architecture/ARCHITECTURE.md) | 전체 구성도, 기술 스택, 백엔드·프런트 구조 |
| [DOMAIN.md](2-architecture/DOMAIN.md) | 엔티티, 반려동물 정책 규칙, 검색 정렬 |
| [DATABASE.md](2-architecture/DATABASE.md) | 테이블, 인덱스, 마이그레이션 이력 |
| [API.md](2-architecture/API.md) | API 목록 (상세는 Swagger) |
| [DECISIONS.md](2-architecture/DECISIONS.md) | 설계 결정 기록 ADR-001 ~ |

## 3-data — 공공데이터
| 문서 | 내용 |
|---|---|
| [DATA_SOURCES.md](3-data/DATA_SOURCES.md) | TourAPI 오퍼레이션, 확인한 사실, 라이선스·출처 표시, 검토한 추가 출처 |
| [DATA_PIPELINE.md](3-data/DATA_PIPELINE.md) | 매일 배치 3단계, 상세 지연 적재, 설정, 수동 실행 |
| [DATA_STATUS.md](3-data/DATA_STATUS.md) | 장소·정책·사진 보유 현황과 조회 쿼리 |

## 4-development — 개발 규칙
| 문서 | 내용 |
|---|---|
| [RULES.md](4-development/RULES.md) | 코딩 규칙 (프런트·백엔드·API 응답) |
| [GIT_WORKFLOW.md](4-development/GIT_WORKFLOW.md) | 브랜치, 커밋 메시지, 태그·버전 |
| [TESTING.md](4-development/TESTING.md) | 테스트 종류, 테스트 DB, 실행 방법, CI |

## 5-operations — 운영
| 문서 | 내용 |
|---|---|
| [DEPLOYMENT.md](5-operations/DEPLOYMENT.md) | Docker Compose 실행, 환경변수, 재배포, 로컬 개발 |
| [RUNBOOK.md](5-operations/RUNBOOK.md) | 배치 확인, 장애 대응, 서비스키 교체, 백업 |
| [OCI_SERVER.md](5-operations/OCI_SERVER.md) | OCI 서버(main-arm-01) 정보, 접속, 키 보관, SSH 복구 절차 |

## 6-project — 진행 관리
| 문서 | 내용 |
|---|---|
| [ROADMAP.md](6-project/ROADMAP.md) | 버전 규칙과 버전별 계획, 작업 규칙 |
| [BACKLOG.md](6-project/BACKLOG.md) | 진행 중·남은 일, 다음 버전 후보 |
| [CHANGELOG.md](6-project/CHANGELOG.md) | 날짜별·버전별 변경 이력 |
| [sprints/](6-project/sprints/) | v1.0 Sprint 0~4 작업 기록 (Task별 상세) |

## 7-reports — 산출물
| 문서 | 내용 |
|---|---|
| [PROJECT_REPORT.md](7-reports/PROJECT_REPORT.md) | v1.0 결과 보고서 (기능, 수치, 문제 해결 사례) |
| [RETROSPECTIVE.md](7-reports/RETROSPECTIVE.md) | 회고 |

## archive — 보관
처음 설계 문서(`SYSTEM_DESIGN.md`, 옛 `ROADMAP`, `summaries/`, 세션 템플릿). 지금 시스템과 다른 내용이 있으니 참고용으로만 본다.

---

## 문서 갱신 규칙

| 언제 | 무엇을 |
|---|---|
| Task를 끝낼 때 | 해당 버전(또는 Sprint) 기록에 체크와 완료 기록, CHANGELOG 한 줄 |
| 결정을 내렸을 때 | DECISIONS.md에 ADR 추가 |
| 구조·API·DB·배치가 바뀔 때 | 해당 상시 문서 (ARCHITECTURE, API, DATABASE, DATA_PIPELINE 등) |
| 버전을 마감할 때 | README, DATA_STATUS 수치, CHANGELOG 버전 항목, 회고 추가, 태그 |

Sprint 기록 속 파일 경로(`docs/TASKS.md` 등)는 작성 당시 기준이다. 현재 위치는 이 문서를 본다.

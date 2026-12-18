package com.petspot.domain.place.entity;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Point;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 반려동물 동반 장소 JPA 엔티티 (PostGIS Location 포함)
 */
@Entity
@Table(name = "places")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Place {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "public_data_id", unique = true, length = 100)
    private String publicDataId;

    /** 데이터 출처: 한국관광공사 TourAPI (TSK-DATA-016, ADR-016) */
    public static final String DATA_SOURCE_TOURAPI = "TOURAPI";
    /** 데이터 출처: 한국문화정보원 반려동물 동반 문화시설 CSV. publicDataId는 {@code kcisa:} 접두어 */
    public static final String DATA_SOURCE_KCISA = "KCISA";

    /**
     * 데이터 출처: 행정안전부 인허가 조회서비스 (동물병원 등, TSK-DATA-018, ADR-017). publicDataId는 {@code mois:} 접두어 + 관리번호
     */
    public static final String DATA_SOURCE_MOIS = "MOIS";

    /** 장소 데이터 출처 ({@link #DATA_SOURCE_TOURAPI} / {@link #DATA_SOURCE_KCISA} / {@link #DATA_SOURCE_MOIS}), 직접 등록한 장소는 null */
    @Column(name = "data_source", length = 20)
    private String dataSource;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "category_name", nullable = false, length = 100)
    private String categoryName;

    @Column(name = "address", nullable = false, columnDefinition = "TEXT")
    private String address;

    @Column(name = "location", nullable = false, columnDefinition = "GEOMETRY(Point, 4326)")
    private Point location;

    @Column(name = "latitude", nullable = false, columnDefinition = "NUMERIC(10, 7)")
    private Double latitude;

    @Column(name = "longitude", nullable = false, columnDefinition = "NUMERIC(10, 7)")
    private Double longitude;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "operating_hours", columnDefinition = "TEXT")
    private String operatingHours;

    @Column(name = "image_url", columnDefinition = "TEXT")
    private String imageUrl;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** 리뷰가 하나도 없는 장소의 평점 값 (TSK-BE-032) */
    public static final BigDecimal NO_REVIEW_RATING = new BigDecimal("0.0");

    /** 리뷰 평균 평점(소수 첫째 자리). 리뷰가 없으면 {@link #NO_REVIEW_RATING} */
    @Column(name = "rating", precision = 2, scale = 1)
    private BigDecimal rating;

    @Column(name = "review_count")
    private Integer reviewCount;

    @Column(name = "max_weight_limit_kg", precision = 4, scale = 1)
    private BigDecimal maxWeightLimitKg;

    /**
     * 동반 가능 반려동물 크기 목록 (JSONB, 예: ["SMALL", "MEDIUM"])
     * PetSizeCategory 문자열 값으로 저장된다.
     *
     * <p><b>TSK-DATA-008 (ADR-007) NULL 정책:</b> {@code null} = 아직 검증되지 않음(미확인),
     * 빈 리스트 {@code []} = 실제 근거로 "허용 크기 없음"이 확인됨, 값이 채워진 리스트 = 실제
     * 근거로 확인된 허용 크기 목록. 근거 없이 전체 크기 허용으로 채우지 않는다 - 과거에는 생성자가
     * {@code null} 입력을 자동으로 전체 허용 목록으로 치환했으나, 이는 "정보 없음"과 "실제로 전체
     * 허용됨"을 구분하지 못하게 하는 버그였다(TSK-DATA-006 ADR-007에서 식별, 이번 작업에서 제거).
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "allowed_sizes", columnDefinition = "jsonb")
    private List<String> allowedSizes;

    /**
     * <b>TSK-DATA-008 (ADR-007) NULL 정책:</b> {@code null} = 아직 검증되지 않음(미확인),
     * {@code false} = 실제 근거로 불가능함이 확인됨, {@code true} = 실제 근거로 가능함이 확인됨.
     */
    @Column(name = "is_indoor_allowed")
    private Boolean isIndoorAllowed;

    /** {@link #isIndoorAllowed}와 동일한 NULL 정책을 따른다. */
    @Column(name = "is_outdoor_allowed")
    private Boolean isOutdoorAllowed;

    /** {@link #isIndoorAllowed}와 동일한 NULL 정책을 따른다. */
    @Column(name = "has_off_leash_zone")
    private Boolean hasOffLeashZone;

    /** 정책 출처: TourAPI detailPetTour2 자동 반영 (TSK-DATA-010, ADR-009) */
    public static final String POLICY_SOURCE_TOURAPI = "TOURAPI";
    /** 정책 출처: 관리자가 검증한 값 - TourAPI 재동기화로 덮어쓰지 않는다 */
    public static final String POLICY_SOURCE_ADMIN = "ADMIN";
    /** 정책 출처: 한국문화정보원 CSV (TSK-DATA-016). 문화정보원에서 들여온 장소의 정책 */
    public static final String POLICY_SOURCE_KCISA = "KCISA";

    /**
     * 전용 컬럼이 없는 반려동물 정책 해석 결과와 원문 (예: accompanyScope, leashRequired, carrierRequired,
     * vaccinationRequired, maxPetCount, allowedPetsText, requirementsText, etcText). 근거 없는 항목은 키 자체가 없다.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pet_policy_detail", columnDefinition = "jsonb")
    private Map<String, Object> petPolicyDetail;

    /** 정책 값 출처 ({@link #POLICY_SOURCE_TOURAPI} / {@link #POLICY_SOURCE_ADMIN}), 정책이 없으면 null */
    @Column(name = "pet_policy_source", length = 20)
    private String petPolicySource;

    /** 마지막 TourAPI 정책 조회 시각. null이면 아직 조회 전이라 배치가 우선 처리한다 */
    @Column(name = "pet_policy_synced_at")
    private ZonedDateTime petPolicySyncedAt;

    /** TourAPI 상세 정보(개요/운영시간)를 마지막으로 조회한 시각. null이면 상세 화면 첫 조회 시 가져온다 */
    @Column(name = "detail_synced_at")
    private ZonedDateTime detailSyncedAt;

    /** TourAPI 장소 유형 코드 (12 관광지, 14 문화시설, 15 행사, 25 여행코스, 28 레포츠, 32 숙박, 38 쇼핑, 39 음식점) */
    @Column(name = "content_type_id", length = 10)
    private String contentTypeId;

    /** 목록용 작은 대표 이미지 (TourAPI firstimage2). 없으면 화면은 imageUrl을 쓴다 */
    @Column(name = "thumbnail_url", columnDefinition = "TEXT")
    private String thumbnailUrl;

    /** 대표 이미지 공공누리 유형 (TourAPI cpyrhtDivCd, 예: Type1 출처표시 / Type3 출처표시+변경금지) */
    @Column(name = "image_copyright_type", length = 10)
    private String imageCopyrightType;

    /** 상세 부가 정보 (homepage, parking, infoCenter, babyCarriage, useFee). 값이 없는 항목은 키가 없다 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail_info", columnDefinition = "jsonb")
    private Map<String, String> detailInfo;

    /** 상세 사진 목록. 각 항목 키: url(원본), thumbnailUrl(작은 이미지), copyrightType(공공누리 유형) */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "gallery_images", columnDefinition = "jsonb")
    private List<Map<String, String>> galleryImages;

    /** TourAPI가 숨긴(showflag=0) 시각. 값이 있으면 검색·지도·홈에서 제외한다 (TSK-DATA-012) */
    @Column(name = "hidden_at")
    private ZonedDateTime hiddenAt;

    /** 관리자가 숨긴 시각 (폐업 제보 승인, TSK-BE-046). 값이 있으면 공공데이터 동기화가 다시 보이게 하지 않는다 */
    @Column(name = "admin_hidden_at")
    private ZonedDateTime adminHiddenAt;

    /** 관리자가 확인한 칸 ({@link #FIELD_PHONE}, {@link #FIELD_OPERATING_HOURS}). 공공데이터 동기화가 덮어쓰지 않는다 (TSK-BE-046) */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "admin_locked_fields", columnDefinition = "jsonb")
    private List<String> adminLockedFields;

    public static final String FIELD_PHONE = "phone";
    public static final String FIELD_OPERATING_HOURS = "operatingHours";

    /**
     * TourAPI 장소 정보 수정 시각(modifiedtime). 바뀐 장소만 정책·상세를 다시 조회하는 기준 (TSK-DATA-012).
     * 문화정보원 장소는 원본의 최종작성일(정보 기준일)을 담는다 (TSK-DATA-016).
     */
    @Column(name = "public_data_modified_at")
    private ZonedDateTime publicDataModifiedAt;

    /**
     * 방문자 확인일: 승인된 제보 반영, 같이 다녀왔어요 기록이 있는 리뷰, "아직 그대로예요" 확인 중 가장 늦은 때 (TSK-BE-049).
     * 마지막 확인일은 이 값과 공식 기준일(publicDataModifiedAt) 중 늦은 날이다.
     */
    @Column(name = "last_confirmed_at")
    private ZonedDateTime lastConfirmedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private ZonedDateTime updatedAt;

    @Builder
    public Place(UUID id, String publicDataId, String name, String category, String categoryName,
                 String address, Point location, Double latitude, Double longitude, String phone,
                 String operatingHours, String imageUrl, String description, BigDecimal rating,
                 Integer reviewCount, BigDecimal maxWeightLimitKg, List<String> allowedSizes,
                 Boolean isIndoorAllowed, Boolean isOutdoorAllowed, Boolean hasOffLeashZone, String dataSource) {
        this.id = id;
        this.publicDataId = publicDataId;
        this.dataSource = dataSource;
        this.name = name;
        this.category = category;
        this.categoryName = categoryName != null ? categoryName : category;
        this.address = address;
        this.location = location;
        this.latitude = latitude;
        this.longitude = longitude;
        this.phone = phone;
        this.operatingHours = operatingHours;
        this.imageUrl = imageUrl;
        this.description = description;
        // TSK-BE-032: 리뷰가 없는 장소의 평점은 0.0으로 통일한다(리뷰 전부 삭제 시 재계산 결과와 동일).
        // 과거 기본값 5.0은 리뷰 없는 장소를 만점으로 노출하고 인기 장소(평점 내림차순) 상위에 올리는 문제가 있었다.
        // 화면에서는 reviewCount == 0 이면 평점 대신 "리뷰 없음"으로 표시한다.
        this.rating = rating != null ? rating : NO_REVIEW_RATING;
        this.reviewCount = reviewCount != null ? reviewCount : 0;
        // TSK-DATA-008 (ADR-007): 반려동물 정책 필드는 실제 근거 없이 기본값을 채우지 않는다.
        // null 입력을 그대로 유지한다("아직 검증되지 않음") - maxWeightLimitKg와 동일한 정책.
        this.maxWeightLimitKg = maxWeightLimitKg;
        this.allowedSizes = allowedSizes;
        this.isIndoorAllowed = isIndoorAllowed;
        this.isOutdoorAllowed = isOutdoorAllowed;
        this.hasOffLeashZone = hasOffLeashZone;
    }

    /**
     * 기존 장소 데이터 수정을 위한 도메인 메서드 (Setter 금지)
     */
    public void updateDetails(String name, String address, Point location, Double latitude, Double longitude,
                              String imageUrl, String phone, String categoryName) {
        this.name = name;
        this.address = address;
        this.location = location;
        this.latitude = latitude;
        this.longitude = longitude;
        if (imageUrl != null && !imageUrl.isBlank()) {
            this.imageUrl = imageUrl;
        }
        if (phone != null && !phone.isBlank() && !isAdminLocked(FIELD_PHONE)) {
            this.phone = phone;
        }
        if (categoryName != null && !categoryName.isBlank()) {
            this.categoryName = categoryName;
        }
    }

    /**
     * TourAPI {@code detailPetTour2}에서 해석한 반려동물 정책을 반영한다 (TSK-DATA-010, ADR-009).
     *
     * <p>관리자가 검증한 정책({@link #POLICY_SOURCE_ADMIN})은 덮어쓰지 않고 조회 시각만 기록한다.
     * 해석하지 못한 항목은 null 그대로 반영한다(ADR-007 - 근거 없는 기본값 금지).
     *
     * @return 정책 값을 실제로 갱신했으면 true, 관리자 값 보호로 건너뛰었으면 false
     */
    public boolean applyTourApiPetPolicy(BigDecimal maxWeightLimitKg, List<String> allowedSizes, Boolean indoorAllowed,
                                         Map<String, Object> policyDetail, ZonedDateTime syncedAt) {
        this.petPolicySyncedAt = syncedAt;
        if (POLICY_SOURCE_ADMIN.equals(this.petPolicySource)) {
            return false;
        }
        this.maxWeightLimitKg = maxWeightLimitKg;
        this.allowedSizes = allowedSizes;
        this.isIndoorAllowed = indoorAllowed;
        this.petPolicyDetail = policyDetail;
        this.petPolicySource = POLICY_SOURCE_TOURAPI;
        return true;
    }

    /**
     * TourAPI에 이 장소의 반려동물 정책이 등록되어 있지 않음을 기록한다.
     * 이전에 TourAPI에서 가져온 정책이 있었다면(출처 TOURAPI) 더 이상 근거가 없으므로 비운다. 관리자 값은 유지한다.
     */
    public void markTourApiPetPolicyNotProvided(ZonedDateTime syncedAt) {
        this.petPolicySyncedAt = syncedAt;
        if (POLICY_SOURCE_TOURAPI.equals(this.petPolicySource)) {
            this.maxWeightLimitKg = null;
            this.allowedSizes = null;
            this.isIndoorAllowed = null;
            this.petPolicyDetail = null;
            this.petPolicySource = null;
        }
    }

    /**
     * TourAPI 상세 정보(detailCommon2 개요, detailIntro2 운영시간)를 반영한다.
     * 값이 없는(null) 항목은 기존 값을 지우지 않는다 - 조회 시각만 기록해 다시 호출하지 않게 한다.
     */
    public void applyTourApiDetail(String description, String operatingHours, Map<String, String> detailInfo,
                                   List<Map<String, String>> galleryImages, ZonedDateTime syncedAt) {
        if (description != null && !description.isBlank()) {
            this.description = description;
        }
        if (operatingHours != null && !operatingHours.isBlank() && !isAdminLocked(FIELD_OPERATING_HOURS)) {
            this.operatingHours = operatingHours;
        }
        if (detailInfo != null && !detailInfo.isEmpty()) {
            this.detailInfo = detailInfo;
        }
        if (galleryImages != null && !galleryImages.isEmpty()) {
            this.galleryImages = galleryImages;
            useFirstGalleryImageAsCoverIfMissing();
        }
        this.detailSyncedAt = syncedAt;
    }

    /**
     * 목록 응답에 대표 사진이 없는 장소(숙박 78%, 음식점·카페 44%)는 상세 사진 첫 장을 대표 사진으로 쓴다 (TSK-DATA-013).
     */
    private void useFirstGalleryImageAsCoverIfMissing() {
        if (imageUrl != null && !imageUrl.isBlank()) {
            return;
        }
        Map<String, String> first = galleryImages.get(0);
        this.imageUrl = first.get("url");
        this.thumbnailUrl = first.get("thumbnailUrl");
        this.imageCopyrightType = first.get("copyrightType");
    }

    /**
     * TourAPI 목록 응답(areaBasedList2)에서 오는 분류·이미지 메타 정보를 반영한다.
     * 신규 생성(매퍼)과 재적재 시 기존 장소 갱신(수집 서비스) 양쪽에서 같은 규칙으로 쓴다.
     */
    public void applyTourApiListInfo(String category, String categoryName, String contentTypeId,
                                     String thumbnailUrl, String imageCopyrightType) {
        if (category != null && !category.isBlank()) {
            this.category = category;
        }
        if (categoryName != null && !categoryName.isBlank()) {
            this.categoryName = categoryName;
        }
        this.contentTypeId = contentTypeId;
        // 목록에 사진이 없으면(null) 상세 사진에서 채운 대표 사진 정보를 지우지 않는다 (TSK-DATA-013)
        if (thumbnailUrl != null) {
            this.thumbnailUrl = thumbnailUrl;
        }
        if (imageCopyrightType != null) {
            this.imageCopyrightType = imageCopyrightType;
        }
    }

    /**
     * TourAPI 증분 동기화에서 이 장소의 수정 시각을 받았을 때 호출한다 (TSK-DATA-012).
     * <p>처음 보는 수정 시각이면 정책·상세를 다시 조회하도록 조회 시각을 비운다(정책 배치와 상세 화면이 다시 가져감).
     * 관리자가 검증한 정책은 재조회해도 덮어쓰지 않는다({@link #applyTourApiPetPolicy}). 숨겨져 있었다면 다시 노출한다.
     *
     * <p>수정 시각을 저장한 적이 없는 장소(증분 동기화 도입 전 적재분)는 우리 DB에 등록된 시각과 비교한다 -
     * 적재 이후에 TourAPI에서 수정됐으면 바뀐 것으로 본다.
     *
     * @param modifiedAt TourAPI modifiedtime
     * @return 정보가 바뀌어 재조회 대상으로 만들었으면 true
     */
    /** 방문자가 이 장소 정보를 확인했다 (TSK-BE-049). 더 늦은 때만 남긴다 */
    public void markConfirmed(ZonedDateTime at) {
        if (at != null && (lastConfirmedAt == null || at.isAfter(lastConfirmedAt))) {
            this.lastConfirmedAt = at;
        }
    }

    public boolean applyPublicDataModified(ZonedDateTime modifiedAt) {
        unhide();
        if (modifiedAt == null) {
            return false;
        }
        ZonedDateTime known = publicDataModifiedAt != null ? publicDataModifiedAt : createdAt;
        this.publicDataModifiedAt = modifiedAt;
        boolean changed = known == null || modifiedAt.isAfter(known);
        if (changed) {
            this.petPolicySyncedAt = null;
            this.detailSyncedAt = null;
        }
        return changed;
    }

    /** TourAPI가 이 장소를 숨겼음(showflag=0)을 기록한다. 이미 숨겨져 있으면 처음 시각을 유지한다 (TSK-DATA-012) */
    public void hideFromPublicData(ZonedDateTime now) {
        if (this.hiddenAt == null) {
            this.hiddenAt = now;
        }
    }

    /** 공공데이터에서 다시 영업·노출 중으로 확인된 장소를 검색에 다시 보이게 한다. 관리자가 숨긴 장소는 그대로 둔다 (TSK-BE-046) */
    public void unhide() {
        if (this.adminHiddenAt == null) {
            this.hiddenAt = null;
        }
    }

    /**
     * 행정안전부 인허가 한 건(영업 중)을 반영한다 (TSK-DATA-018, ADR-017). 새로 만든 장소와 바뀐 장소 모두 쓴다.
     *
     * <p>운영시간·부가 정보는 인허가 데이터에 없어 건드리지 않는다({@link #applyKcisaHospitalHours}로 따로 채움).
     * TourAPI 상세·정책 조회 대상이 아니므로 조회 시각을 지금으로 채운다(문화정보원 장소와 같은 방식).
     *
     * @param modifiedAt 인허가 데이터의 최종 수정 시각. 다음 동기화에서 바뀌었는지 비교하는 기준
     */
    public void applyMoisInfo(String category, String categoryName, String name, String address, Point location,
                              Double latitude, Double longitude, String phone, ZonedDateTime modifiedAt,
                              ZonedDateTime now) {
        this.dataSource = DATA_SOURCE_MOIS;
        this.category = category;
        this.categoryName = categoryName;
        this.name = name;
        this.address = address;
        this.location = location;
        this.latitude = latitude;
        this.longitude = longitude;
        if (!isAdminLocked(FIELD_PHONE)) {
            this.phone = phone;
        }
        this.publicDataModifiedAt = modifiedAt;
        this.detailSyncedAt = now;
        this.petPolicySyncedAt = now;
        unhide();
    }

    /**
     * 문화정보원 CSV에서 같은 병원으로 맞춰진 행의 진료 시간·홈페이지를 붙인다 (TSK-DATA-018, ADR-017).
     * 값이 없는 항목은 기존 값을 지우지 않는다.
     */
    public void applyKcisaHospitalHours(String operatingHours, String homepage) {
        if (operatingHours != null && !operatingHours.isBlank() && !isAdminLocked(FIELD_OPERATING_HOURS)) {
            this.operatingHours = operatingHours;
        }
        if (homepage != null && !homepage.isBlank()) {
            Map<String, String> info = this.detailInfo != null
                    ? new java.util.LinkedHashMap<>(this.detailInfo) : new java.util.LinkedHashMap<>();
            info.put("homepage", homepage);
            this.detailInfo = info;
        }
    }

    /** 관리자가 확인한 칸이라 공공데이터 동기화가 덮어쓰면 안 되는지 (TSK-BE-046) */
    public boolean isAdminLocked(String field) {
        return adminLockedFields != null && adminLockedFields.contains(field);
    }

    /**
     * 승인한 동반 조건 제보를 반영한다 (TSK-BE-046, ADR-018). 준 칸만 바꾸고 출처를 {@link #POLICY_SOURCE_ADMIN}으로 해
     * TourAPI·문화정보원 동기화가 덮어쓰지 않게 한다.
     *
     * @param values allowedSizes(List), maxWeightKg(BigDecimal), indoorAllowed·outdoorAllowed·leashFreeZone(Boolean) 중 일부
     * @return 바뀐 칸별 {before, after}
     */
    public Map<String, Map<String, Object>> applyAdminPolicy(Map<String, Object> values) {
        Map<String, Map<String, Object>> changes = new java.util.LinkedHashMap<>();
        if (values.containsKey("allowedSizes")) {
            @SuppressWarnings("unchecked")
            List<String> sizes = List.copyOf((List<String>) values.get("allowedSizes"));
            changes.put("allowedSizes", change(this.allowedSizes, sizes));
            this.allowedSizes = sizes;
        }
        if (values.containsKey("maxWeightKg")) {
            BigDecimal weight = new BigDecimal(values.get("maxWeightKg").toString());
            changes.put("maxWeightKg", change(this.maxWeightLimitKg, weight));
            this.maxWeightLimitKg = weight;
        }
        if (values.containsKey("indoorAllowed")) {
            changes.put("indoorAllowed", change(this.isIndoorAllowed, values.get("indoorAllowed")));
            this.isIndoorAllowed = (Boolean) values.get("indoorAllowed");
        }
        if (values.containsKey("outdoorAllowed")) {
            changes.put("outdoorAllowed", change(this.isOutdoorAllowed, values.get("outdoorAllowed")));
            this.isOutdoorAllowed = (Boolean) values.get("outdoorAllowed");
        }
        if (values.containsKey("leashFreeZone")) {
            changes.put("leashFreeZone", change(this.hasOffLeashZone, values.get("leashFreeZone")));
            this.hasOffLeashZone = (Boolean) values.get("leashFreeZone");
        }
        changes.put("petPolicySource", change(this.petPolicySource, POLICY_SOURCE_ADMIN));
        this.petPolicySource = POLICY_SOURCE_ADMIN;
        return changes;
    }

    /**
     * 승인한 전화·운영시간 제보를 반영하고, 그 칸을 공공데이터 동기화가 덮어쓰지 않게 잠근다 (TSK-BE-046)
     *
     * @return 바뀐 칸별 {before, after}
     */
    public Map<String, Map<String, Object>> applyAdminInfo(Map<String, Object> values) {
        Map<String, Map<String, Object>> changes = new java.util.LinkedHashMap<>();
        List<String> locked = adminLockedFields != null ? new java.util.ArrayList<>(adminLockedFields) : new java.util.ArrayList<>();
        if (values.containsKey(FIELD_PHONE)) {
            String phone = (String) values.get(FIELD_PHONE);
            changes.put(FIELD_PHONE, change(this.phone, phone));
            this.phone = phone;
            if (!locked.contains(FIELD_PHONE)) locked.add(FIELD_PHONE);
        }
        if (values.containsKey(FIELD_OPERATING_HOURS)) {
            String hours = (String) values.get(FIELD_OPERATING_HOURS);
            changes.put(FIELD_OPERATING_HOURS, change(this.operatingHours, hours));
            this.operatingHours = hours;
            if (!locked.contains(FIELD_OPERATING_HOURS)) locked.add(FIELD_OPERATING_HOURS);
        }
        this.adminLockedFields = locked;
        return changes;
    }

    /**
     * 폐업·동반 중단 제보 승인: 검색·지도·홈에서 숨기고, 공공데이터 동기화가 다시 보이게 하지 않는다 (TSK-BE-046)
     *
     * @return 바뀐 칸별 {before, after}
     */
    public Map<String, Map<String, Object>> hideByAdmin(ZonedDateTime now) {
        Map<String, Map<String, Object>> changes = new java.util.LinkedHashMap<>();
        changes.put("hiddenAt", change(this.hiddenAt, this.hiddenAt != null ? this.hiddenAt : now));
        changes.put("adminHiddenAt", change(this.adminHiddenAt, now));
        if (this.hiddenAt == null) {
            this.hiddenAt = now;
        }
        this.adminHiddenAt = now;
        return changes;
    }

    private static Map<String, Object> change(Object before, Object after) {
        Map<String, Object> change = new java.util.LinkedHashMap<>();
        change.put("before", before);
        change.put("after", after);
        return change;
    }

    /** 상세 정보를 TourAPI에서 가져와야 하는지 (공공데이터 장소이고 아직 조회 전) */
    public boolean needsTourApiDetail() {
        return isTourApiPlace() && detailSyncedAt == null;
    }

    /**
     * TourAPI에서 온 장소인지. 문화정보원 장소(TSK-DATA-016)는 publicDataId가 있어도 TourAPI 상세·정책을 조회하지 않는다.
     * 출처 컬럼이 없던 시절 적재분과의 호환을 위해 출처가 비어 있으면 publicDataId 유무로 판단한다.
     */
    public boolean isTourApiPlace() {
        if (dataSource != null) {
            return DATA_SOURCE_TOURAPI.equals(dataSource);
        }
        return publicDataId != null;
    }

    /**
     * 문화정보원 CSV 한 행의 정보를 반영한다 (TSK-DATA-016, ADR-016). 새로 들여온 장소와 다시 들여올 때 모두 쓴다.
     *
     * <p>TourAPI 상세·정책 조회 대상이 아니므로 조회 시각을 지금으로 채워, 출처 구분을 모르는 이전 버전 배치도 건드리지 않게 한다.
     * 관리자가 검증한 정책은 덮어쓰지 않는다.
     */
    public void applyKcisaInfo(String name, String category, String categoryName, String address, Point location,
                               Double latitude, Double longitude, String phone, String operatingHours,
                               String description, Map<String, String> detailInfo,
                               BigDecimal maxWeightLimitKg, List<String> allowedSizes, Boolean indoorAllowed,
                               Boolean outdoorAllowed, Map<String, Object> policyDetail,
                               ZonedDateTime writtenAt, ZonedDateTime now) {
        this.dataSource = DATA_SOURCE_KCISA;
        this.name = name;
        this.category = category;
        this.categoryName = categoryName;
        this.address = address;
        this.location = location;
        this.latitude = latitude;
        this.longitude = longitude;
        if (!isAdminLocked(FIELD_PHONE)) {
            this.phone = phone;
        }
        if (!isAdminLocked(FIELD_OPERATING_HOURS)) {
            this.operatingHours = operatingHours;
        }
        this.description = description;
        this.detailInfo = detailInfo;
        this.publicDataModifiedAt = writtenAt;
        this.detailSyncedAt = now;
        this.petPolicySyncedAt = now;
        if (!POLICY_SOURCE_ADMIN.equals(this.petPolicySource)) {
            this.maxWeightLimitKg = maxWeightLimitKg;
            this.allowedSizes = allowedSizes;
            this.isIndoorAllowed = indoorAllowed;
            this.isOutdoorAllowed = outdoorAllowed;
            this.petPolicyDetail = policyDetail;
            this.petPolicySource = POLICY_SOURCE_KCISA;
        }
    }

    /**
     * TourAPI 장소와 같은 곳으로 판정된 문화정보원 행의 정책으로 <b>비어 있는 칸만</b> 채운다 (ADR-016, TourAPI 우선).
     * 관리자가 검증한 정책은 건드리지 않는다. TourAPI 정책이 다시 조회되면 TourAPI 값으로 바뀐다.
     *
     * @return 채운 항목 이름 목록 (없으면 빈 목록)
     */
    public List<String> fillMissingPetPolicyFromKcisa(BigDecimal maxWeightLimitKg, List<String> allowedSizes,
                                                      Boolean indoorAllowed, Boolean outdoorAllowed,
                                                      Map<String, Object> policyDetail) {
        List<String> filled = new java.util.ArrayList<>();
        if (POLICY_SOURCE_ADMIN.equals(this.petPolicySource)) {
            return filled;
        }
        if (this.maxWeightLimitKg == null && maxWeightLimitKg != null) {
            this.maxWeightLimitKg = maxWeightLimitKg;
            filled.add("maxWeightLimitKg");
        }
        if (this.allowedSizes == null && allowedSizes != null) {
            this.allowedSizes = allowedSizes;
            filled.add("allowedSizes");
        }
        if (this.isIndoorAllowed == null && indoorAllowed != null) {
            this.isIndoorAllowed = indoorAllowed;
            filled.add("isIndoorAllowed");
        }
        if (this.isOutdoorAllowed == null && outdoorAllowed != null) {
            this.isOutdoorAllowed = outdoorAllowed;
            filled.add("isOutdoorAllowed");
        }
        if (policyDetail != null && !policyDetail.isEmpty()) {
            Map<String, Object> merged = this.petPolicyDetail != null
                    ? new java.util.LinkedHashMap<>(this.petPolicyDetail) : new java.util.LinkedHashMap<>();
            for (Map.Entry<String, Object> e : policyDetail.entrySet()) {
                if (!merged.containsKey(e.getKey())) {
                    merged.put(e.getKey(), e.getValue());
                    filled.add(e.getKey());
                }
            }
            this.petPolicyDetail = merged;
        }
        if (!filled.isEmpty() && this.petPolicySource == null) {
            this.petPolicySource = POLICY_SOURCE_KCISA;
        }
        return filled;
    }

    /**
     * 리뷰 등록/수정/삭제 시 평균 평점 및 리뷰 개수를 갱신하는 도메인 메서드
     */
    public void updateRatingAndReviewCount(BigDecimal newRating, Integer newReviewCount) {
        this.rating = newRating != null ? newRating : NO_REVIEW_RATING;
        this.reviewCount = newReviewCount != null ? newReviewCount : 0;
    }
}

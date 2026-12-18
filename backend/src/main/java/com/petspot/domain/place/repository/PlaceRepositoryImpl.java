package com.petspot.domain.place.repository;

import com.petspot.domain.place.dto.AreaPlaceRow;
import com.petspot.domain.place.dto.PlaceSearchCondition;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.dto.QPlaceSearchResponseDto;
import com.petspot.domain.place.entity.QPlace;
import com.petspot.domain.review.entity.QReview;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberTemplate;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * QueryDSL + PostGIS 기반 커스텀 Place Repository 구현체
 * PostGIS Spatial Index (GIST) 및 ST_DWithin() 기반 반경 거리 검색 최적화
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class PlaceRepositoryImpl implements PlaceRepositoryCustom {

    private static final int SRID_WGS84 = 4326;
    private static final double METERS_PER_KM = 1000.0;
    private static final String SHOPPING_CATEGORY = "SHOPPING";
    /**
     * 동반 장소가 아닌 편의 시설 카테고리 (동물병원·미용, TSK-BE-041, ADR-017). 카테고리를 고를 때만 검색되고,
     * 반려동물 동반 조건(크기·체중) 필터를 적용하지 않는다.
     */
    public static final List<String> SERVICE_CATEGORIES = List.of("HOSPITAL", "SALON");

    private final JPAQueryFactory queryFactory;

    @Override
    public List<PlaceSearchResponseDto> searchPlaces(PlaceSearchCondition condition) {
        return searchPlaces(condition, Pageable.unpaged()).getContent();
    }

    @Override
    public Page<PlaceSearchResponseDto> searchPlaces(PlaceSearchCondition condition, Pageable pageable) {
        long startTime = System.currentTimeMillis();
        log.debug("Executing QueryDSL place search with ST_DWithin & Pageable: lat={}, lon={}, radiusKm={}, page={}, size={}",
                condition.getLatitude(), condition.getLongitude(), condition.getRadiusKm(),
                pageable.isPaged() ? pageable.getPageNumber() : 0,
                pageable.isPaged() ? pageable.getPageSize() : "unpaged");

        QPlace place = QPlace.place;

        // 1. 위경도 기준 거리 계산 표현식 (ST_Distance geography 기반 거리(km) 계산)
        NumberTemplate<Double> distanceExpression = null;
        if (condition.getLatitude() != null && condition.getLongitude() != null) {
            distanceExpression = Expressions.numberTemplate(Double.class,
                    "ST_Distance(geography({0}), geography(ST_SetSRID(ST_MakePoint({1}, {2}), 4326))) / 1000.0",
                    place.location, condition.getLongitude(), condition.getLatitude());
        }

        // TSK-BE-041: 동물병원·미용은 카테고리를 골랐을 때만 나오고, 동반 조건 필터는 적용하지 않는다 (ADR-017)
        boolean serviceCategory = hasText(condition.getCategory()) && SERVICE_CATEGORIES.contains(condition.getCategory());
        BooleanExpression[] whereConditions = new BooleanExpression[]{
                place.hiddenAt.isNull(), // TourAPI가 숨긴 장소 제외 (TSK-DATA-012). 상세 조회는 리뷰·즐겨찾기 링크를 위해 유지
                stDWithin(condition.getLatitude(), condition.getLongitude(), condition.getRadiusKmOrDefault()),
                hasText(condition.getCategory()) ? categoryEq(condition.getCategory()) : place.category.notIn(SERVICE_CATEGORIES),
                keywordContains(condition.getKeyword()),
                serviceCategory ? null : maxWeightGte(condition.getMaxWeight()),
                serviceCategory ? null : sizeCategoryAllowed(condition.getSizeCategory(), condition.isSizeVerifiedOnlyEnabled())
        };

        // TSK-FE-019: 크기 조건이 있으면 허용이 확인된 장소를 먼저, 크기 정보가 없는 장소를 뒤에 둔다.
        List<OrderSpecifier<?>> orders = new ArrayList<>();
        if (!serviceCategory && hasText(condition.getSizeCategory()) && !condition.isSizeVerifiedOnlyEnabled()) {
            orders.add(new CaseBuilder()
                    .when(allowedSizesIsNull()).then(1)
                    .otherwise(0)
                    .asc());
        }
        // TSK-FE-020: 카테고리를 고르지 않았으면 쇼핑(전체의 약 90%)을 다른 장소 뒤에 둔다.
        // 결과 수는 그대로이고, 쇼핑 카테고리를 고르면 평소처럼 정렬된다.
        if (!hasText(condition.getCategory())) {
            orders.add(new CaseBuilder()
                    .when(place.category.eq(SHOPPING_CATEGORY)).then(1)
                    .otherwise(0)
                    .asc());
        }
        if (distanceExpression != null) {
            orders.add(distanceExpression.asc());
        } else {
            orders.add(place.rating.desc());
            // TSK-BE-038: 평점순이면 같은 평점 안에서 사진 있는 장소를 먼저 (리뷰 없는 9천여 곳이 모두 0.0이라 효과가 크다).
            // 거리순은 동점이 거의 없어 적용하지 않는다. 결과 수는 그대로.
            // TSK-BE-039: 공식 사진이 없어도 리뷰 사진(방문자 사진)이 있으면 사진 있는 장소로 본다.
            QReview review = QReview.review;
            BooleanExpression hasReviewPhoto = JPAExpressions.selectOne()
                    .from(review)
                    .where(review.place.id.eq(place.id),
                            review.deleted.isFalse(),
                            review.imageUrl.isNotNull(),
                            review.imageUrl.isNotEmpty())
                    .exists();
            orders.add(new CaseBuilder()
                    .when(place.imageUrl.isNull().or(place.imageUrl.isEmpty()).and(hasReviewPhoto.not())).then(1)
                    .otherwise(0)
                    .asc());
        }
        orders.add(place.reviewCount.desc());
        // 마지막 정렬 기준은 반드시 고유해야 한다. 동점(예: 리뷰 없는 장소 9천여 곳이 모두 평점 0.0)이면
        // PostgreSQL이 LIMIT/OFFSET마다 순서를 임의로 정해, 페이지끼리 같은 장소가 겹치거나 빠졌다.
        orders.add(place.id.asc());

        var query = queryFactory
                .select(projection(distanceExpression != null ? distanceExpression : Expressions.nullExpression(Double.class)))
                .from(place)
                .where(whereConditions)
                .orderBy(orders.toArray(new OrderSpecifier<?>[0]));

        if (pageable.isPaged()) {
            query.offset(pageable.getOffset()).limit(pageable.getPageSize());
        }

        List<PlaceSearchResponseDto> content = query.fetch();

        // 2. Total Count 쿼리
        Long total = queryFactory
                .select(place.count())
                .from(place)
                .where(whereConditions)
                .fetchOne();

        long totalCount = total != null ? total : 0L;
        long elapsedTime = System.currentTimeMillis() - startTime;
        log.debug("[QUERYDSL PAGE SUCCESS] Search completed. Total: {}, Time: {} ms", totalCount, elapsedTime);

        return new org.springframework.data.domain.PageImpl<>(content, pageable.isPaged() ? pageable : Pageable.unpaged(), totalCount);
    }

    @Override
    public Optional<PlaceSearchResponseDto> findPlaceDetail(UUID placeId) {
        QPlace place = QPlace.place;

        PlaceSearchResponseDto result = queryFactory
                .select(projection(Expressions.nullExpression(Double.class)))
                .from(place)
                .where(place.id.eq(placeId))
                .fetchOne();

        return Optional.ofNullable(result);
    }

    /** 검색·상세·추천이 같이 쓰는 응답 모양 */
    private static QPlaceSearchResponseDto projection(com.querydsl.core.types.Expression<Double> distance) {
        QPlace place = QPlace.place;
        return new QPlaceSearchResponseDto(
                place.id,
                place.publicDataId,
                place.name,
                place.category,
                place.categoryName,
                place.address,
                place.latitude,
                place.longitude,
                place.phone,
                place.operatingHours,
                place.description,
                place.imageUrl,
                place.rating,
                place.reviewCount,
                place.maxWeightLimitKg,
                place.allowedSizes,
                distance,
                place.thumbnailUrl,
                place.imageCopyrightType,
                place.detailInfo,
                place.galleryImages,
                place.petPolicyDetail,
                place.isIndoorAllowed,
                place.dataSource,
                place.publicDataModifiedAt,
                place.lastConfirmedAt
        );
    }

    /**
     * 맞춤 추천 후보 (TSK-BE-050): 한 유형에서 반경 안 가까운 순 {@code limit}곳. 숨긴 장소 제외,
     * 반려동물이 들어갈 수 없다고 확인된 곳(허용 크기 [] · 다른 크기만 · 체중 초과) 제외. 크기 정보가 없는 곳은 남긴다.
     */
    @Override
    public List<PlaceSearchResponseDto> findRecommendationCandidates(double latitude, double longitude, double radiusKm,
                                                                     String category, String sizeCategory,
                                                                     Double petWeightKg, int limit) {
        QPlace place = QPlace.place;
        NumberTemplate<Double> distance = Expressions.numberTemplate(Double.class,
                "ST_Distance(geography({0}), geography(ST_SetSRID(ST_MakePoint({1}, {2}), 4326))) / 1000.0",
                place.location, longitude, latitude);
        BooleanExpression noPetsConfirmed = Expressions.booleanTemplate("cast(jsonb_array_length({0}) as integer) = 0",
                place.allowedSizes);
        return queryFactory
                .select(projection(distance))
                .from(place)
                .where(place.hiddenAt.isNull(),
                        place.category.eq(category),
                        stDWithin(latitude, longitude, radiusKm),
                        allowedSizesIsNull().or(noPetsConfirmed.not()),
                        maxWeightGte(petWeightKg),
                        sizeCategoryAllowed(sizeCategory, false))
                .orderBy(distance.asc(), place.id.asc())
                .limit(limit)
                .fetch();
    }

    @Override
    public List<AreaPlaceRow> findAreaIndexRows() {
        QPlace place = QPlace.place;
        BooleanExpression noPetsConfirmed = Expressions.booleanTemplate("cast(jsonb_array_length({0}) as integer) = 0",
                place.allowedSizes);
        return queryFactory
                .select(Projections.constructor(AreaPlaceRow.class,
                        place.id,
                        place.address,
                        place.category,
                        place.allowedSizes,
                        place.isIndoorAllowed,
                        place.lastConfirmedAt,
                        place.rating,
                        place.reviewCount,
                        new CaseBuilder().when(place.imageUrl.isNotNull().and(place.imageUrl.isNotEmpty())).then(true)
                                .otherwise(false)))
                .from(place)
                .where(place.hiddenAt.isNull(),
                        place.address.isNotNull(),
                        place.category.in(SERVICE_CATEGORIES)
                                .or(allowedSizesIsNull())
                                .or(noPetsConfirmed.not()))
                .fetch();
    }

    @Override
    public List<PlaceSearchResponseDto> findListItems(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        QPlace place = QPlace.place;
        return queryFactory
                .select(projection(Expressions.nullExpression(Double.class)))
                .from(place)
                .where(place.id.in(ids))
                .fetch();
    }

    /**
     * PostGIS ST_DWithin() 기반 공간 반경 필터 (PostgreSQL GIST 공간 인덱스 사용)
     * ST_DWithin(location::geography, ST_SetSRID(ST_MakePoint(lon, lat), 4326)::geography, radiusMeters)
     */
    private BooleanExpression stDWithin(Double latitude, Double longitude, Double radiusKm) {
        if (latitude == null || longitude == null || radiusKm == null) {
            return null;
        }
        double radiusMeters = radiusKm * METERS_PER_KM;
        return Expressions.booleanTemplate(
                "cast(ST_DWithin(geography({0}), geography(ST_SetSRID(ST_MakePoint({1}, {2}), 4326)), {3}) as boolean) = true",
                QPlace.place.location, longitude, latitude, radiusMeters
        );
    }

    /**
     * 카테고리 일치 조건 (CAFE, HOTEL, PARK, HOSPITAL, SALON)
     */
    private BooleanExpression categoryEq(String category) {
        return (category != null && !category.isBlank()) ? QPlace.place.category.eq(category) : null;
    }

    /**
     * 장소명 또는 주소 키워드 검색 조건 (LIKE %keyword%)
     */
    private BooleanExpression keywordContains(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return QPlace.place.name.containsIgnoreCase(keyword)
                .or(QPlace.place.address.containsIgnoreCase(keyword));
    }

    /**
     * 동반 가능 최대 체중 조건 (maxWeightLimitKg IS NULL OR maxWeightLimitKg >= 펫체중)
     */
    private BooleanExpression maxWeightGte(Double petWeight) {
        if (petWeight == null) {
            return null;
        }
        return QPlace.place.maxWeightLimitKg.isNull()
                .or(QPlace.place.maxWeightLimitKg.goe(petWeight));
    }

    /**
     * 반려동물 크기 조건 (TSK-FE-019, ADR-007의 null=미검증 원칙)
     * <ul>
     *   <li>allowed_sizes에 sizeCategory가 포함 → 허용 확인, 포함</li>
     *   <li>allowed_sizes가 null → 크기 정보 없음(미확인), verifiedOnly=false면 포함(정렬로 뒤에 둠)</li>
     *   <li>allowed_sizes가 있는데 sizeCategory가 없음 → 허용되지 않음이 확인됨, 항상 제외</li>
     * </ul>
     * PostgreSQL jsonb_exists(jsonb, text) 함수로 배열 내 최상위 요소 존재 여부를 확인한다.
     */
    private BooleanExpression sizeCategoryAllowed(String sizeCategory, boolean verifiedOnly) {
        if (!hasText(sizeCategory)) {
            return null;
        }
        BooleanExpression allowed = Expressions.booleanTemplate(
                "cast(jsonb_exists({0}, {1}) as boolean) = true",
                QPlace.place.allowedSizes, sizeCategory
        );
        return verifiedOnly ? allowed : allowedSizesIsNull().or(allowed);
    }

    private BooleanExpression allowedSizesIsNull() {
        return Expressions.booleanTemplate("{0} is null", QPlace.place.allowedSizes);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}

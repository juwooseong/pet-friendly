package com.petspot.application.recommend;

import com.petspot.api.recommend.dto.RecommendationResponse;
import com.petspot.api.walk.dto.WalkForecastResponse;
import com.petspot.application.review.ReviewPhotoFallbackService;
import com.petspot.application.walk.WalkForecastService;
import com.petspot.domain.favorite.repository.FavoriteRepository;
import com.petspot.domain.pet.entity.Pet;
import com.petspot.domain.pet.repository.PetRepository;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.recommend.RecommendationScorer;
import com.petspot.domain.review.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 맞춤 추천 (TSK-BE-050, ADR-020): 규칙 기반, DB에 있는 장소만.
 *
 * <ol>
 *   <li>상황: 로그인·대표 반려동물(크기·체중), 오늘 산책 예보, 즐겨찾기가 가장 많은 유형</li>
 *   <li>후보: 동반 유형(카페·숙박·공원·쇼핑·문화)마다 반경 안 가까운 곳 {@value #CANDIDATES_PER_CATEGORY}곳.
 *       유형별로 받는 것은 쇼핑이 동반 장소의 대부분이라 가까운 순으로만 받으면 쇼핑만 남기 때문.
 *       10km 안 후보가 10곳보다 적으면 30km</li>
 *   <li>점수·고르기: {@link RecommendationScorer}</li>
 * </ol>
 * 산책 예보는 바깥 API라 DB 트랜잭션 밖에서 부른다(못 받으면 날씨 없이 추천).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationService {

    static final List<String> CATEGORIES = List.of("CAFE", "HOTEL", "PARK", "SHOPPING", "CULTURE");
    static final int CANDIDATES_PER_CATEGORY = 30;
    static final double RADIUS_KM = 10.0;
    static final double EXPANDED_RADIUS_KM = 30.0;
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final PlaceRepository placeRepository;
    private final PetRepository petRepository;
    private final FavoriteRepository favoriteRepository;
    private final ReviewRepository reviewRepository;
    private final ReviewPhotoFallbackService reviewPhotoFallbackService;
    private final WalkForecastService walkForecastService;

    /** @param userId 로그인한 회원, 로그인 전이면 null */
    public RecommendationResponse recommend(UUID userId, double latitude, double longitude) {
        Optional<Pet> pet = userId != null ? petRepository.findRepresentativePet(userId) : Optional.empty();
        String mode = userId == null ? "GUEST" : pet.isPresent() ? "PET" : "NO_PET";
        String size = pet.map(p -> p.getSizeCategory().name()).orElse(null);
        Double weight = pet.map(Pet::getWeightKg).map(w -> w.doubleValue()).orElse(null);

        RecommendationResponse.Weather weather = todayWeather(latitude, longitude);
        String favoriteCategory = userId != null ? favoriteCategory(userId) : null;

        double radius = RADIUS_KM;
        List<PlaceSearchResponseDto> candidates = candidates(latitude, longitude, radius, size, weight);
        boolean expanded = false;
        if (candidates.size() < RecommendationScorer.RESULT_LIMIT) {
            radius = EXPANDED_RADIUS_KM;
            candidates = candidates(latitude, longitude, radius, size, weight);
            expanded = true;
        }

        Set<UUID> visited = visitedPlaceIds(candidates, pet.orElse(null));
        RecommendationScorer.Context context = new RecommendationScorer.Context(
                pet.map(Pet::getSizeCategory).orElse(null),
                weather != null ? weather.grade() : null,
                favoriteCategory, radius, ZonedDateTime.now(KOREA));
        List<RecommendationScorer.Scored> picked = RecommendationScorer.pick(
                candidates.stream().map(p -> new RecommendationScorer.Candidate(p, visited.contains(p.getId()))).toList(),
                context);

        List<PlaceSearchResponseDto> places = picked.stream().map(RecommendationScorer.Scored::place).toList();
        reviewPhotoFallbackService.fillMissing(places, PlaceSearchResponseDto::getId, PlaceSearchResponseDto::getImageUrl,
                (place, photo) -> place.useReviewPhoto(photo.imageUrl(), photo.thumbnailUrl()));

        log.info("[RECOMMEND] mode={}, weather={}, radiusKm={}, candidates={}, picked={}",
                mode, weather != null ? weather.grade() : null, radius, candidates.size(), picked.size());
        return new RecommendationResponse(
                mode,
                pet.map(p -> new RecommendationResponse.Pet(p.getName(), p.getSizeCategory().name(), p.getWeightKg())).orElse(null),
                weather,
                (int) radius,
                expanded,
                picked.stream().map(s -> new RecommendationResponse.Item(s.place(), s.score(), s.reasons(), s.group())).toList());
    }

    private List<PlaceSearchResponseDto> candidates(double lat, double lng, double radius, String size, Double weight) {
        List<PlaceSearchResponseDto> all = new ArrayList<>();
        for (String category : CATEGORIES) {
            all.addAll(placeRepository.findRecommendationCandidates(lat, lng, radius, category, size, weight,
                    CANDIDATES_PER_CATEGORY));
        }
        return all;
    }

    /** 오늘 산책 예보 등급. 바깥 API가 실패하면 null (추천은 날씨 없이) */
    private RecommendationResponse.Weather todayWeather(double latitude, double longitude) {
        try {
            WalkForecastResponse forecast = walkForecastService.getForecast(latitude, longitude);
            if (forecast == null || forecast.days() == null || forecast.days().isEmpty()) {
                return null;
            }
            WalkForecastResponse.Day today = forecast.days().get(0);
            return new RecommendationResponse.Weather(today.grade(), today.gradeLabel());
        } catch (RuntimeException e) {
            log.warn("[RECOMMEND] walk forecast unavailable, recommending without weather: {}", e.getMessage());
            return null;
        }
    }

    private String favoriteCategory(UUID userId) {
        List<Object[]> rows = favoriteRepository.countCategories(userId);
        return rows.isEmpty() ? null : (String) rows.get(0)[0];
    }

    /** 같이 다녀왔어요 기록: 반려동물이 있으면 그 크기의 기록, 없으면 아무 기록 */
    private Set<UUID> visitedPlaceIds(List<PlaceSearchResponseDto> candidates, Pet pet) {
        if (candidates.isEmpty()) {
            return Set.of();
        }
        List<UUID> ids = candidates.stream().map(PlaceSearchResponseDto::getId).toList();
        return new HashSet<>(pet != null
                ? reviewRepository.findPlaceIdsWithVisitSize(ids, pet.getSizeCategory())
                : reviewRepository.findPlaceIdsWithVisit(ids));
    }
}

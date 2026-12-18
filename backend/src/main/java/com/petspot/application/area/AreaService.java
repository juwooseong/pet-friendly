package com.petspot.application.area;

import com.petspot.api.area.dto.AreaListResponse;
import com.petspot.api.area.dto.AreaListResponse.TypeCount;
import com.petspot.api.area.dto.AreaPageResponse;
import com.petspot.api.area.dto.PlaceAreaResponse;
import com.petspot.application.review.ReviewPhotoFallbackService;
import com.petspot.domain.area.AreaAddress;
import com.petspot.domain.area.AreaType;
import com.petspot.domain.area.Romanizer;
import com.petspot.domain.area.Sido;
import com.petspot.domain.place.dto.AreaPlaceRow;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.global.dto.PageResponse;
import com.petspot.global.error.exception.AreaNotFoundException;
import com.petspot.global.error.exception.PlaceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 지역×유형 모음 (TSK-BE-051, ADR-022). 장소 주소를 시도·시군구로 나눠 모으고, 장소가 3곳 이상인 조합만 색인 대상.
 * 전체 장소(수만 곳)의 지역·요약 칸만 메모리에 들고 10분마다 다시 만든다 — 새 장소는 늦어도 10분 뒤 모음에 들어간다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AreaService {

    public static final int MIN_PLACES = 3;
    static final Duration REFRESH_AFTER = Duration.ofMinutes(10);
    static final int DEFAULT_PAGE_SIZE = 30;
    static final int MAX_PAGE_SIZE = 100;
    static final int NEARBY_LIMIT = 12;
    static final int RECENT_DAYS = 30;

    private final PlaceRepository placeRepository;
    private final ReviewPhotoFallbackService reviewPhotoFallbackService;

    private volatile Snapshot snapshot;

    record Entry(AreaPlaceRow row, Sido sido, String sigungu, AreaType type) {
    }

    /** sigunguSlugs: 시도별 slug → 시군구 이름 */
    record Snapshot(Instant builtAt, List<Entry> entries, Map<Sido, Map<String, String>> sigunguBySlug) {
    }

    @Transactional(readOnly = true)
    public AreaListResponse listAreas() {
        Snapshot snap = snapshot();
        Map<Sido, List<Entry>> bySido = snap.entries().stream()
                .collect(Collectors.groupingBy(Entry::sido, () -> new EnumMap<>(Sido.class), Collectors.toList()));
        List<AreaListResponse.SidoItem> sidos = new ArrayList<>();
        bySido.forEach((sido, entries) -> {
            Map<String, List<Entry>> bySigungu = entries.stream().filter(e -> e.sigungu() != null)
                    .collect(Collectors.groupingBy(Entry::sigungu, TreeMap::new, Collectors.toList()));
            List<AreaListResponse.SigunguItem> sigungus = new ArrayList<>();
            bySigungu.forEach((name, list) -> {
                List<TypeCount> types = typeCounts(list);
                if (!types.isEmpty()) {
                    sigungus.add(new AreaListResponse.SigunguItem(Romanizer.sigunguSlug(name), name,
                            AreaAddress.label(sido, name), types));
                }
            });
            List<TypeCount> types = typeCounts(entries);
            if (!types.isEmpty() || !sigungus.isEmpty()) {
                sidos.add(new AreaListResponse.SidoItem(sido.slug(), sido.officialName(), sido.shortName(), types, sigungus));
            }
        });
        return new AreaListResponse(MIN_PLACES, sidos);
    }

    /**
     * @param sigunguSlug 없으면 시도 전체 모음
     */
    @Transactional(readOnly = true)
    public AreaPageResponse getArea(String sidoSlug, String sigunguSlug, String typeSlug, int page, int size) {
        Sido sido = Sido.fromSlug(sidoSlug).orElseThrow(AreaNotFoundException::new);
        AreaType type = AreaType.fromSlug(typeSlug).orElseThrow(AreaNotFoundException::new);
        Snapshot snap = snapshot();
        String sigungu = null;
        if (sigunguSlug != null) {
            sigungu = Optional.ofNullable(snap.sigunguBySlug().get(sido)).map(m -> m.get(sigunguSlug))
                    .orElseThrow(AreaNotFoundException::new);
        }
        String area = sigungu;
        Predicate<Entry> inArea = e -> e.sido() == sido && (area == null || area.equals(e.sigungu()));
        List<Entry> areaEntries = snap.entries().stream().filter(inArea).toList();
        List<Entry> matched = areaEntries.stream().filter(e -> e.type() == type).sorted(order(type)).toList();
        if (matched.isEmpty()) {
            throw new AreaNotFoundException();
        }

        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int pageIndex = Math.max(page, 0);
        List<UUID> pageIds = matched.stream().skip((long) pageIndex * pageSize).limit(pageSize)
                .map(e -> e.row().id()).toList();
        Map<UUID, PlaceSearchResponseDto> found = placeRepository.findListItems(pageIds).stream()
                .collect(Collectors.toMap(PlaceSearchResponseDto::getId, Function.identity()));
        List<PlaceSearchResponseDto> content = pageIds.stream().map(found::get).filter(Objects::nonNull).toList();
        reviewPhotoFallbackService.fillMissing(content, PlaceSearchResponseDto::getId, PlaceSearchResponseDto::getImageUrl,
                (place, photo) -> place.useReviewPhoto(photo.imageUrl(), photo.thumbnailUrl()));

        List<TypeCount> otherTypes = typeCounts(areaEntries).stream()
                .filter(t -> !t.type().equals(type.slug())).toList();

        return new AreaPageResponse(
                new AreaPageResponse.Region(sido.slug(), sido.officialName(), sido.shortName()),
                sigungu == null ? null : new AreaPageResponse.Region(sigunguSlug, sigungu, AreaAddress.label(sido, sigungu)),
                new AreaPageResponse.TypeInfo(type.slug(), type.category(), type.label(), type.companion()),
                AreaAddress.label(sido, sigungu),
                matched.size() >= MIN_PLACES,
                summary(matched, type),
                PageResponse.of(content, pageIndex, pageSize, matched.size()),
                otherTypes,
                nearby(snap, sido, sigungu, type));
    }

    /**
     * 장소의 지역 경로 (TSK-FE-051). 주소를 읽을 수 없거나 모음에 없는 유형이면 빈 값.
     * 숨긴 장소도 상세는 열리므로 경로는 주되, 모음 수에는 들어가지 않는다.
     */
    @Transactional(readOnly = true)
    public Optional<PlaceAreaResponse> placeArea(UUID placeId) {
        Place place = placeRepository.findById(placeId).orElseThrow(PlaceNotFoundException::new);
        Optional<AreaType> type = AreaType.fromCategory(place.getCategory());
        Optional<AreaAddress> address = AreaAddress.parse(place.getAddress());
        if (type.isEmpty() || address.isEmpty()) {
            return Optional.empty();
        }
        Sido sido = address.get().sido();
        String sigungu = address.get().sigungu();
        long count = snapshot().entries().stream()
                .filter(e -> e.sido() == sido && e.type() == type.get() && (sigungu == null || sigungu.equals(e.sigungu())))
                .count();
        AreaType t = type.get();
        return Optional.of(new PlaceAreaResponse(
                new AreaPageResponse.Region(sido.slug(), sido.officialName(), sido.shortName()),
                sigungu == null ? null
                        : new AreaPageResponse.Region(Romanizer.sigunguSlug(sigungu), sigungu, AreaAddress.label(sido, sigungu)),
                new AreaPageResponse.TypeInfo(t.slug(), t.category(), t.label(), t.companion()),
                count, count >= MIN_PLACES));
    }

    /** 다음 요청에서 새로 만든다 (테스트·관리용) */
    public void invalidate() {
        snapshot = null;
    }

    private Snapshot snapshot() {
        Snapshot current = snapshot;
        if (current != null && current.builtAt().plus(REFRESH_AFTER).isAfter(Instant.now())) {
            return current;
        }
        synchronized (this) {
            current = snapshot;
            if (current == null || !current.builtAt().plus(REFRESH_AFTER).isAfter(Instant.now())) {
                current = build();
                snapshot = current;
            }
            return current;
        }
    }

    private Snapshot build() {
        long started = System.currentTimeMillis();
        List<Entry> entries = new ArrayList<>();
        Map<Sido, Map<String, String>> sigunguBySlug = new EnumMap<>(Sido.class);
        for (AreaPlaceRow row : placeRepository.findAreaIndexRows()) {
            Optional<AreaType> type = AreaType.fromCategory(row.category());
            Optional<AreaAddress> address = AreaAddress.parse(row.address());
            if (type.isEmpty() || address.isEmpty()) {
                continue;
            }
            AreaAddress a = address.get();
            entries.add(new Entry(row, a.sido(), a.sigungu(), type.get()));
            if (a.sigungu() != null) {
                String previous = sigunguBySlug.computeIfAbsent(a.sido(), s -> new HashMap<>())
                        .putIfAbsent(Romanizer.sigunguSlug(a.sigungu()), a.sigungu());
                if (previous != null && !previous.equals(a.sigungu())) {
                    log.warn("[AREA] slug collision in {}: {} / {}", a.sido(), previous, a.sigungu());
                }
            }
        }
        log.info("[AREA] index built: {} places in {} ms", entries.size(), System.currentTimeMillis() - started);
        return new Snapshot(Instant.now(), List.copyOf(entries), sigunguBySlug);
    }

    /** 3곳 이상인 유형만, 유형 순서대로 */
    private static List<TypeCount> typeCounts(List<Entry> entries) {
        Map<AreaType, Long> counts = entries.stream()
                .collect(Collectors.groupingBy(Entry::type, () -> new EnumMap<>(AreaType.class), Collectors.counting()));
        return counts.entrySet().stream()
                .filter(e -> e.getValue() >= MIN_PLACES)
                .map(e -> new TypeCount(e.getKey().slug(), e.getKey().category(), e.getKey().label(), e.getValue()))
                .toList();
    }

    /** 크기 정보가 있는 곳 먼저(동반 장소만) → 평점 → 리뷰 수 → 사진 있는 곳 → id */
    private static Comparator<Entry> order(AreaType type) {
        Comparator<Entry> sizeKnownFirst = Comparator.comparing(e -> type.companion() && e.row().allowedSizes() == null);
        return sizeKnownFirst
                .thenComparing(e -> Optional.ofNullable(e.row().rating()).orElse(BigDecimal.ZERO), Comparator.reverseOrder())
                .thenComparing(e -> Optional.ofNullable(e.row().reviewCount()).orElse(0), Comparator.reverseOrder())
                .thenComparing(e -> !Boolean.TRUE.equals(e.row().hasImage()))
                .thenComparing(e -> e.row().id());
    }

    private static AreaPageResponse.Summary summary(List<Entry> entries, AreaType type) {
        ZonedDateTime recent = ZonedDateTime.now().minusDays(RECENT_DAYS);
        long recentlyConfirmed = entries.stream()
                .filter(e -> e.row().lastConfirmedAt() != null && e.row().lastConfirmedAt().isAfter(recent)).count();
        if (!type.companion()) {
            return new AreaPageResponse.Summary(entries.size(), 0, 0, 0, 0, recentlyConfirmed);
        }
        long smallOnly = entries.stream().filter(e -> List.of("SMALL").equals(e.row().allowedSizes())).count();
        long largeOk = entries.stream().filter(e -> e.row().allowedSizes() != null && e.row().allowedSizes().contains("LARGE")).count();
        long sizeUnknown = entries.stream().filter(e -> e.row().allowedSizes() == null).count();
        long indoorOk = entries.stream().filter(e -> Boolean.TRUE.equals(e.row().indoorAllowed())).count();
        return new AreaPageResponse.Summary(entries.size(), smallOnly, largeOk, sizeUnknown, indoorOk, recentlyConfirmed);
    }

    /** 같은 시도에서 같은 유형 모음(3곳 이상): 시군구 모음이면 다른 시군구, 시도 모음이면 그 안의 시군구 */
    private static List<AreaPageResponse.AreaLink> nearby(Snapshot snap, Sido sido, String sigungu, AreaType type) {
        Map<String, Long> counts = snap.entries().stream()
                .filter(e -> e.sido() == sido && e.type() == type && e.sigungu() != null && !e.sigungu().equals(sigungu))
                .collect(Collectors.groupingBy(Entry::sigungu, LinkedHashMap::new, Collectors.counting()));
        return counts.entrySet().stream()
                .filter(e -> e.getValue() >= MIN_PLACES)
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(NEARBY_LIMIT)
                .map(e -> new AreaPageResponse.AreaLink(sido.slug(), Romanizer.sigunguSlug(e.getKey()),
                        AreaAddress.label(sido, e.getKey()), e.getValue()))
                .toList();
    }
}

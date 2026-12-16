package com.petspot.domain.place.repository;

import com.petspot.domain.place.entity.Place;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * 반려동물 동반 장소 Spring Data JPA Repository
 */
@Repository
public interface PlaceRepository extends JpaRepository<Place, UUID>, PlaceRepositoryCustom {

    /**
     * 공공데이터 고유 ID(publicDataId)로 장소 존재 여부 및 조회 (중복 저장 방지용)
     */
    Optional<Place> findByPublicDataId(String publicDataId);

    /**
     * 출처·카테고리별 전체 장소 (숨긴 장소 포함). 행정안전부 인허가 동기화·문화정보원 진료 시간 붙이기에 쓴다 (TSK-DATA-018)
     */
    java.util.List<Place> findAllByDataSourceAndCategory(String dataSource, String category);

    /**
     * 공공데이터 고유 ID(publicDataId) 존재 여부 확인
     */
    boolean existsByPublicDataId(String publicDataId);

    /**
     * 홈 대시보드 인기 장소 (평점 → 리뷰 수 → 최근 등록 순). 쇼핑은 다른 장소 뒤로 (TSK-FE-022, 검색의 TSK-FE-020과 같은 규칙).
     * TourAPI가 숨긴 장소는 제외 (TSK-DATA-012). 동물병원·미용은 동반 장소가 아니라 제외 (TSK-BE-041).
     */
    @org.springframework.data.jpa.repository.Query("""
            select p from Place p
            where p.hiddenAt is null and p.category not in ('HOSPITAL', 'SALON')
            order by case when p.category = 'SHOPPING' then 1 else 0 end,
                     p.rating desc, p.reviewCount desc, p.createdAt desc, p.id
            """)
    java.util.List<Place> findPopularPlaces(org.springframework.data.domain.Pageable pageable);

    /**
     * 홈 대시보드 최근 등록 장소. 쇼핑은 다른 장소 뒤로 (TSK-FE-022). 숨긴 장소 제외 (TSK-DATA-012).
     * 동물병원·미용 제외 (TSK-BE-041) - 병원 5천여 곳이 한꺼번에 들어오면 최근 등록이 병원으로만 채워진다.
     */
    @org.springframework.data.jpa.repository.Query("""
            select p from Place p
            where p.hiddenAt is null and p.category not in ('HOSPITAL', 'SALON')
            order by case when p.category = 'SHOPPING' then 1 else 0 end, p.createdAt desc, p.id
            """)
    java.util.List<Place> findRecentPlaces(org.springframework.data.domain.Pageable pageable);

    /**
     * 사이트맵에 넣을 장소 (SEO). 홈·"전체" 검색과 같은 기준: 숨긴 장소와 동물병원·미용은 뺀다 (TSK-DATA-012, TSK-BE-041).
     */
    @org.springframework.data.jpa.repository.Query("""
            select new com.petspot.domain.place.dto.PlaceSitemapEntry(p.id, p.updatedAt) from Place p
            where p.hiddenAt is null and p.category not in ('HOSPITAL', 'SALON')
            order by p.createdAt, p.id
            """)
    java.util.List<com.petspot.domain.place.dto.PlaceSitemapEntry> findSitemapEntries();

    /**
     * TourAPI 반려동물 정책(detailPetTour2)을 아직 조회하지 않은 공공데이터 장소 (TSK-DATA-010).
     * 조회 시각이 없는 장소만 대상이라 배치를 여러 날에 나눠 실행해도 이어서 처리된다.
     *
     * <p>쇼핑이 아닌 장소부터 고른다 (TSK-DATA-011). 쇼핑은 전체의 약 90%지만 정책 문구가 거의 없다(조회한 779곳 중 6곳). 관광지·레포츠·숙박·음식점 등을
     * 먼저 조회해야 하루 호출 한도 안에서 쓸모 있는 정책이 빨리 채워진다. 같은 그룹 안에서는 최근 등록 순.
     */
    @org.springframework.data.jpa.repository.Query("""
            select p from Place p
            where p.publicDataId is not null and p.petPolicySyncedAt is null and p.hiddenAt is null
              and (p.dataSource is null or p.dataSource = 'TOURAPI')
            order by case when p.category = 'SHOPPING' then 1 else 0 end, p.createdAt desc
            """)
    java.util.List<Place> findPendingPetPolicySync(org.springframework.data.domain.Pageable pageable);

    /**
     * 대표 사진이 없고 아직 TourAPI 상세(사진 목록 포함)를 받지 않은 공공데이터 장소 (TSK-DATA-013).
     * 배치가 상세를 미리 받아 첫 사진을 대표 사진으로 채운다. 쇼핑이 아닌 장소부터, 같은 그룹 안에서는 최근 등록 순.
     */
    @org.springframework.data.jpa.repository.Query("""
            select p from Place p
            where p.publicDataId is not null and p.hiddenAt is null and p.detailSyncedAt is null
              and (p.dataSource is null or p.dataSource = 'TOURAPI')
              and (p.imageUrl is null or p.imageUrl = '')
            order by case when p.category = 'SHOPPING' then 1 else 0 end, p.createdAt desc
            """)
    java.util.List<Place> findMissingImagePendingDetail(org.springframework.data.domain.Pageable pageable);

    /**
     * 좌표 주변(미터)의 TourAPI 장소 - 문화정보원 행이 기존 장소와 같은 곳인지 판정할 후보 (TSK-DATA-016).
     * 숨긴 장소는 제외한다.
     */
    @org.springframework.data.jpa.repository.Query(nativeQuery = true, value = """
            select * from places p
            where p.hidden_at is null
              and (p.data_source = 'TOURAPI' or (p.data_source is null and p.public_data_id is not null))
              and ST_DWithin(CAST(p.location AS geography), CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography), :meters)
            """)
    java.util.List<Place> findTourApiPlacesNear(@org.springframework.data.repository.query.Param("lat") double lat,
                                                @org.springframework.data.repository.query.Param("lon") double lon,
                                                @org.springframework.data.repository.query.Param("meters") double meters);
}

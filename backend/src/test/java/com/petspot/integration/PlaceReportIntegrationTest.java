package com.petspot.integration;

import com.petspot.api.report.dto.InfoProposalDto;
import com.petspot.api.report.dto.PlaceReportCreateRequestDto;
import com.petspot.api.report.dto.PlaceReportResponseDto;
import com.petspot.api.report.dto.PolicyProposalDto;
import com.petspot.application.report.PlaceReportService;
import com.petspot.domain.pet.entity.PetSizeCategory;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.report.entity.ReportType;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.DuplicatePendingReportException;
import com.petspot.global.error.exception.ReportDailyLimitException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 장소 정보 수정 제보 (TSK-BE-045), 실DB.
 */
@SpringBootTest
@Transactional
class PlaceReportIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private PlaceReportService placeReportService;
    @Autowired
    private PlaceRepository placeRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("동반 조건 제보는 대기로 저장되고 장소는 바뀌지 않으며, 내 제보 목록에 최신순으로 나온다")
    void submit_policy_and_info_then_list_mine() {
        User user = saveUser();
        Place cafe = savePlace("CAFE");
        Place park = savePlace("PARK");

        placeReportService.submit(user.getId(), cafe.getId(), PlaceReportCreateRequestDto.builder()
                .type(ReportType.POLICY)
                .policy(PolicyProposalDto.builder()
                        .allowedSizes(List.of(PetSizeCategory.LARGE, PetSizeCategory.SMALL, PetSizeCategory.LARGE))
                        .indoorAllowed(true).maxWeightKg(new BigDecimal("25.0")).build())
                // 종류가 다른 값은 무시한다
                .info(InfoProposalDto.builder().phone("02-000-0000").build())
                .description("  대형견도 받아 주셨어요  ")
                .build());
        PlaceReportResponseDto info = placeReportService.submit(user.getId(), park.getId(), PlaceReportCreateRequestDto.builder()
                .type(ReportType.INFO).info(InfoProposalDto.builder().phone(" 031-111-2222 ").operatingHours(" ").build()).build());
        entityManager.flush();
        entityManager.clear();

        List<PlaceReportResponseDto> mine = placeReportService.getMyReports(user.getId());

        assertThat(mine).extracting(PlaceReportResponseDto::id).first().isEqualTo(info.id());
        PlaceReportResponseDto policy = mine.get(1);
        assertThat(policy.status()).isEqualTo("PENDING");
        assertThat(policy.placeName()).isEqualTo(cafe.getName());
        assertThat(policy.proposed()).containsOnlyKeys("allowedSizes", "maxWeightKg", "indoorAllowed");
        assertThat(policy.proposed().get("allowedSizes")).isEqualTo(List.of("SMALL", "LARGE"));
        assertThat(policy.description()).isEqualTo("대형견도 받아 주셨어요");
        assertThat(mine.get(0).proposed()).containsExactly(java.util.Map.entry("phone", "031-111-2222"));
        assertThat(placeRepository.findById(cafe.getId()).orElseThrow().getAllowedSizes()).isNullOrEmpty();
    }

    @Test
    @DisplayName("같은 장소에 대기 중인 내 제보가 있으면 거절, 다른 사람은 보낼 수 있다")
    void one_pending_report_per_user_and_place() {
        User user = saveUser();
        Place place = savePlace("CAFE");
        placeReportService.submit(user.getId(), place.getId(), closed());

        assertThatThrownBy(() -> placeReportService.submit(user.getId(), place.getId(), closed()))
                .isInstanceOf(DuplicatePendingReportException.class);
        assertThat(placeReportService.submit(saveUser().getId(), place.getId(), closed()).status()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("하루 10건을 넘으면 거절")
    void daily_limit() {
        User user = saveUser();
        for (int i = 0; i < PlaceReportService.DAILY_LIMIT; i++) {
            placeReportService.submit(user.getId(), savePlace("PARK").getId(), closed());
        }
        UUID eleventh = savePlace("PARK").getId();

        assertThatThrownBy(() -> placeReportService.submit(user.getId(), eleventh, closed()))
                .isInstanceOf(ReportDailyLimitException.class);
    }

    @Test
    @DisplayName("동물병원은 동반 조건 제보를 받지 않고, 값이 없는 제보·빈 허용 크기는 거절")
    void rejects_invalid_reports() {
        User user = saveUser();
        Place hospital = savePlace("HOSPITAL");
        Place cafe = savePlace("CAFE");

        assertThatThrownBy(() -> placeReportService.submit(user.getId(), hospital.getId(), PlaceReportCreateRequestDto.builder()
                .type(ReportType.POLICY).policy(PolicyProposalDto.builder().indoorAllowed(true).build()).build()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(placeReportService.submit(user.getId(), hospital.getId(), PlaceReportCreateRequestDto.builder()
                .type(ReportType.INFO).info(InfoProposalDto.builder().operatingHours("24시간").build()).build()).type())
                .isEqualTo("INFO");
        assertThatThrownBy(() -> placeReportService.submit(user.getId(), cafe.getId(), PlaceReportCreateRequestDto.builder()
                .type(ReportType.INFO).info(InfoProposalDto.builder().phone(" ").build()).build()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> placeReportService.submit(user.getId(), cafe.getId(), PlaceReportCreateRequestDto.builder()
                .type(ReportType.POLICY).policy(PolicyProposalDto.builder().allowedSizes(List.of()).build()).build()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private PlaceReportCreateRequestDto closed() {
        return PlaceReportCreateRequestDto.builder().type(ReportType.CLOSED).description("문을 닫았어요").build();
    }

    private User saveUser() {
        return userRepository.save(User.register("report-" + UUID.randomUUID() + "@petspot.com", "password123!", "제보자"));
    }

    private Place savePlace(String category) {
        double lat = 34.0167;
        double lon = 124.5336;
        return placeRepository.save(Place.builder()
                .name("제보테스트-" + UUID.randomUUID())
                .category(category)
                .address("테스트 주소")
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(lon, lat)))
                .latitude(lat)
                .longitude(lon)
                .rating(BigDecimal.ZERO)
                .build());
    }
}

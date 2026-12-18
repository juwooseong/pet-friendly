package com.petspot.integration;

import com.petspot.api.report.dto.AdminReportResponseDto;
import com.petspot.api.report.dto.InfoProposalDto;
import com.petspot.api.report.dto.PlaceReportCreateRequestDto;
import com.petspot.api.report.dto.PlaceReportResponseDto;
import com.petspot.api.report.dto.PolicyProposalDto;
import com.petspot.api.report.dto.ReportApproveRequestDto;
import com.petspot.application.report.AdminReportService;
import com.petspot.application.report.PlaceReportService;
import com.petspot.domain.pet.entity.PetSizeCategory;
import com.petspot.domain.place.dto.PlaceSearchCondition;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.report.entity.ReportStatus;
import com.petspot.domain.report.entity.ReportType;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.dto.PageResponse;
import com.petspot.global.error.exception.ReportAlreadyProcessedException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 관리자 제보 처리 (TSK-BE-046), 실DB.
 */
@SpringBootTest
@Transactional
class AdminReportIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private AdminReportService adminReportService;
    @Autowired
    private PlaceReportService placeReportService;
    @Autowired
    private PlaceRepository placeRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;

    private UUID adminId;

    @BeforeEach
    void saveAdmin() {
        adminId = saveUser().getId(); // processed_by는 회원을 참조한다
    }

    @Test
    @DisplayName("동반 조건 제보를 값을 고쳐 승인하면 고친 값이 장소에 들어가고 출처 ADMIN, 바뀐 칸이 제보에 남으며 제보자는 '반영됨'을 본다")
    void approve_policy_with_edited_values() {
        User user = saveUser();
        Place place = savePlace("CAFE");
        PlaceReportResponseDto sent = placeReportService.submit(user.getId(), place.getId(), PlaceReportCreateRequestDto.builder()
                .type(ReportType.POLICY)
                .policy(PolicyProposalDto.builder().allowedSizes(List.of(PetSizeCategory.LARGE)).indoorAllowed(true).build())
                .build());

        AdminReportResponseDto approved = adminReportService.approve(adminId, sent.id(), ReportApproveRequestDto.builder()
                .policy(PolicyProposalDto.builder().allowedSizes(List.of(PetSizeCategory.SMALL, PetSizeCategory.MEDIUM))
                        .maxWeightKg(new BigDecimal("15")).build())
                .build());
        flushAndClear();

        Place saved = placeRepository.findById(place.getId()).orElseThrow();
        assertThat(saved.getAllowedSizes()).containsExactly("SMALL", "MEDIUM");
        assertThat(saved.getMaxWeightLimitKg()).isEqualByComparingTo("15");
        assertThat(saved.getIsIndoorAllowed()).isNull(); // 관리자가 고친 값에 없던 칸은 바꾸지 않는다
        assertThat(saved.getPetPolicySource()).isEqualTo(Place.POLICY_SOURCE_ADMIN);
        assertThat(approved.appliedChanges()).containsKeys("allowedSizes", "maxWeightKg", "petPolicySource");
        PlaceReportResponseDto mine = placeReportService.getMyReports(user.getId()).get(0);
        assertThat(mine.status()).isEqualTo("APPROVED");
        // 처리가 끝났으니 같은 장소에 다시 제보할 수 있다 (대기 제보 1건 부분 유니크)
        assertThat(placeReportService.submit(user.getId(), place.getId(), closed()).status()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("전화 제보 승인은 그 값으로 바꾸고 칸을 잠그며 방문자 확인일을 남긴다, 폐업 승인은 검색에서 숨긴다")
    void approve_info_and_closed() {
        Place place = savePlace("CAFE");
        Place closing = savePlace("PARK");
        UUID infoId = placeReportService.submit(saveUser().getId(), place.getId(), PlaceReportCreateRequestDto.builder()
                .type(ReportType.INFO).info(InfoProposalDto.builder().phone("031-111-2222").build()).build()).id();
        UUID closedId = placeReportService.submit(saveUser().getId(), closing.getId(), closed()).id();

        adminReportService.approve(adminId, infoId, null);
        adminReportService.approve(adminId, closedId, null);
        flushAndClear();

        Place saved = placeRepository.findById(place.getId()).orElseThrow();
        assertThat(saved.getPhone()).isEqualTo("031-111-2222");
        assertThat(saved.isAdminLocked(Place.FIELD_PHONE)).isTrue();
        assertThat(saved.getLastConfirmedAt()).as("반영된 제보는 방문자 확인일 (TSK-BE-049)").isNotNull();
        Place hidden = placeRepository.findById(closing.getId()).orElseThrow();
        assertThat(hidden.getAdminHiddenAt()).isNotNull();
        assertThat(placeRepository.searchPlaces(PlaceSearchCondition.builder().keyword(closing.getName()).build(), PageRequest.of(0, 10))
                .getTotalElements()).isZero();
    }

    @Test
    @DisplayName("거절은 장소를 바꾸지 않고 사유를 제보자에게 보여 주며, 이미 처리한 제보는 다시 처리할 수 없다")
    void reject_and_already_processed() {
        User user = saveUser();
        Place place = savePlace("CAFE");
        UUID id = placeReportService.submit(user.getId(), place.getId(), closed()).id();

        adminReportService.reject(adminId, id, "전화로 확인해 보니 영업 중이에요.");
        flushAndClear();

        assertThat(placeRepository.findById(place.getId()).orElseThrow().getHiddenAt()).isNull();
        PlaceReportResponseDto mine = placeReportService.getMyReports(user.getId()).get(0);
        assertThat(mine.status()).isEqualTo("REJECTED");
        assertThat(mine.rejectReason()).isEqualTo("전화로 확인해 보니 영업 중이에요.");
        assertThatThrownBy(() -> adminReportService.approve(adminId, id, null)).isInstanceOf(ReportAlreadyProcessedException.class);
        assertThatThrownBy(() -> adminReportService.reject(adminId, id, "다시")).isInstanceOf(ReportAlreadyProcessedException.class);
    }

    @Test
    @DisplayName("대기 목록은 오래된 것부터, 제보자·장소의 지금 값과 함께, 대기 수는 totalElements")
    void pending_list_oldest_first_with_current_values() throws InterruptedException {
        Place place = savePlace("CAFE");
        long before = adminReportService.list(ReportStatus.PENDING, 0, 1).getTotalElements();
        UUID first = placeReportService.submit(saveUser().getId(), place.getId(), closed()).id();
        flushAndWait();
        placeReportService.submit(saveUser().getId(), place.getId(), closed());
        flushAndClear();

        PageResponse<AdminReportResponseDto> page = adminReportService.list(ReportStatus.PENDING, 0, 100);

        assertThat(page.getTotalElements()).isEqualTo(before + 2);
        List<AdminReportResponseDto> mine = page.getContent().stream().filter(r -> r.place().id().equals(place.getId())).toList();
        assertThat(mine).hasSize(2);
        assertThat(mine.get(0).id()).isEqualTo(first);
        assertThat(mine.get(0).reporterNickname()).isEqualTo("제보자");
        assertThat(mine.get(0).place().phone()).isEqualTo("02-000-0000");
    }

    private PlaceReportCreateRequestDto closed() {
        return PlaceReportCreateRequestDto.builder().type(ReportType.CLOSED).description("문을 닫았어요").build();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private void flushAndWait() throws InterruptedException {
        entityManager.flush();
        Thread.sleep(5); // 보낸 시각이 같아지지 않게
    }

    private User saveUser() {
        return userRepository.save(User.register("admin-report-" + UUID.randomUUID() + "@petspot.com", "password123!", "제보자"));
    }

    private Place savePlace(String category) {
        double lat = 34.0167;
        double lon = 124.5336;
        return placeRepository.save(Place.builder()
                .name("관리자제보-" + UUID.randomUUID())
                .category(category)
                .address("테스트 주소")
                .phone("02-000-0000")
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(lon, lat)))
                .latitude(lat)
                .longitude(lon)
                .rating(BigDecimal.ZERO)
                .build());
    }
}

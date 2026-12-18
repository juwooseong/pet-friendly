package com.petspot.application.walk;

import com.petspot.api.walk.dto.WalkIndexResponse;
import com.petspot.global.error.exception.WalkIndexUnavailableException;
import com.petspot.infrastructure.publicdata.exception.PublicDataException;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient.Measurement;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient.Station;
import com.petspot.infrastructure.publicdata.walk.KmaGrid;
import com.petspot.infrastructure.publicdata.walk.KmaNowcastClient;
import com.petspot.infrastructure.publicdata.walk.KmaNowcastClient.Nowcast;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class WalkIndexServiceTest {

    private static final double LAT = 37.5665;
    private static final double LNG = 126.9780;
    private static final KmaGrid SEOUL = new KmaGrid(60, 127);
    /** 한국 시간 2026-12-09 11:50 → 날씨는 11:00 발표, 미세먼지는 11시 */
    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 9, 11, 0);

    private final KmaNowcastClient kma = mock(KmaNowcastClient.class);
    private final AirKoreaClient air = mock(AirKoreaClient.class);
    private MutableClock clock;
    private WalkIndexService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(LocalDateTime.of(2026, 12, 9, 11, 50).atZone(WalkIndexService.KST).toInstant());
        service = new WalkIndexService(kma, air, new InMemoryWalkCache(clock), clock);
        given(air.fetchStations()).willReturn(List.of(
                new Station("중구", 37.5644, 126.9750),       // 약 0.3km, 점검 중
                new Station("종로구", 37.5720, 127.0050),     // 약 2.4km
                new Station("부산", 35.1796, 129.0756)));     // 멀다
        given(air.fetchNationwide()).willReturn(Map.of(
                "중구", new Measurement("중구", null, null, null, null, "2026-12-09 11:00"),
                "종로구", new Measurement("종로구", 90, 20, null, null, "2026-12-09 11:00"),
                "부산", new Measurement("부산", 5, 3, 1, 1, "2026-12-09 11:00")));
    }

    @Test
    @DisplayName("날씨와 가장 가까운(값이 있는) 측정소의 미세먼지로 계산한다")
    void combinesWeatherAndNearestStationWithValues() {
        given(kma.fetch(SEOUL, BASE)).willReturn(new Nowcast(7.5, 0.0, 0, 3.0, 73, BASE));

        WalkIndexResponse response = service.getWalkIndex(LAT, LNG);

        // PM10 90 → 나쁨(-35). 기온·바람은 감점 없음
        assertThat(response.score()).isEqualTo(65);
        assertThat(response.grade()).isEqualTo("NORMAL");
        assertThat(response.partial()).isFalse();
        assertThat(response.reasons()).containsExactly("미세먼지가 나빠요. 짧게 걷고 와요.");
        assertThat(response.weather().precipitation()).isEqualTo("없음");
        assertThat(response.weather().observedAt()).isEqualTo(BASE);
        assertThat(response.air().stationName()).isEqualTo("종로구");
        assertThat(response.air().gradeLabel()).isEqualTo("나쁨");
    }

    @Test
    @DisplayName("같은 격자·같은 시각은 다시 부르지 않고, 측정값은 다음 정각 자료를 미리 받는 작업이 새로 받는다")
    void cachesPerGridAndHour() {
        given(kma.fetch(SEOUL, BASE)).willReturn(new Nowcast(7.5, 0.0, 0, 3.0, 73, BASE));

        service.getWalkIndex(LAT, LNG);
        service.getWalkIndex(LAT + 0.001, LNG);  // 같은 격자
        verify(kma, times(1)).fetch(any(), any());
        verify(air, times(1)).fetchNationwide();
        verify(air, times(1)).fetchStations();

        clock.plus(Duration.ofMinutes(35));  // 12:25 → 미세먼지는 12시 자료, 날씨는 아직 11시 발표
        service.getWalkIndex(LAT, LNG);  // 12시 값이 아직 없으니 11시 값을 쓰고 기다리지 않는다
        verify(kma, times(1)).fetch(any(), any());
        verify(air, times(1)).fetchNationwide();
        verify(air, times(1)).fetchStations();

        service.refreshMeasurements();
        service.refreshMeasurements();  // 이미 받았으면 다시 부르지 않는다
        verify(air, times(2)).fetchNationwide();
    }

    @Test
    @DisplayName("새 측정값을 받지 못하면 직전 측정값으로 계속 계산하고, 3시간이 지나면 쓰지 않는다")
    void usesPreviousMeasurementsWhenRefreshFails() {
        given(kma.fetch(any(), any())).willReturn(new Nowcast(7.5, 0.0, 0, 3.0, 73, BASE));
        service.getWalkIndex(LAT, LNG);

        clock.plus(Duration.ofMinutes(35));
        given(air.fetchNationwide()).willThrow(new PublicDataException("timeout"));
        service.refreshMeasurements();
        WalkIndexResponse response = service.getWalkIndex(LAT, LNG);

        assertThat(response.partial()).isFalse();
        assertThat(response.air().measuredAt()).isEqualTo("2026-12-09 11:00");

        clock.plus(Duration.ofHours(3));
        response = service.getWalkIndex(LAT, LNG);
        assertThat(response.air()).isNull();
        assertThat(response.partial()).isTrue();
    }

    @Test
    @DisplayName("이번 정각 자료가 아직 없으면 한 시간 전 자료를 쓴다")
    void fallsBackToPreviousHour() {
        LocalDateTime previous = BASE.minusHours(1);
        given(kma.fetch(SEOUL, BASE)).willReturn(null);
        given(kma.fetch(SEOUL, previous)).willReturn(new Nowcast(2.0, 0.0, 0, 1.0, 60, previous));

        WalkIndexResponse response = service.getWalkIndex(LAT, LNG);

        assertThat(response.weather().observedAt()).isEqualTo(previous);
    }

    @Test
    @DisplayName("날씨를 받지 못하면 미세먼지로만 계산(partial), 5분 동안은 다시 부르지 않는다")
    void partialWhenWeatherFails() {
        given(kma.fetch(any(), any())).willThrow(new PublicDataException("timeout"));

        WalkIndexResponse response = service.getWalkIndex(LAT, LNG);
        service.getWalkIndex(LAT, LNG);

        assertThat(response.partial()).isTrue();
        assertThat(response.weather()).isNull();
        assertThat(response.air()).isNotNull();
        verify(kma, times(1)).fetch(any(), any());

        clock.plus(Duration.ofMinutes(6));
        service.getWalkIndex(LAT, LNG);
        verify(kma, times(2)).fetch(any(), any());
    }

    @Test
    @DisplayName("둘 다 받지 못하면 WalkIndexUnavailableException")
    void unavailableWhenBothFail() {
        given(kma.fetch(any(), any())).willThrow(new PublicDataException("timeout"));
        given(air.fetchNationwide()).willThrow(new PublicDataException("timeout"));

        assertThatThrownBy(() -> service.getWalkIndex(LAT, LNG)).isInstanceOf(WalkIndexUnavailableException.class);
    }

    @Test
    @DisplayName("측정소 목록을 하루 뒤 다시 받지 못하면 예전 목록으로 계속 계산한다")
    void usesPreviousStationsWhenRefreshFails() {
        given(kma.fetch(any(), any())).willReturn(new Nowcast(7.5, 0.0, 0, 3.0, 73, BASE));
        service.getWalkIndex(LAT, LNG);

        clock.plus(Duration.ofDays(1).plusMinutes(1));
        given(air.fetchStations()).willThrow(new PublicDataException("timeout"));
        WalkIndexResponse response = service.getWalkIndex(LAT, LNG);

        assertThat(response.air()).isNotNull();
        assertThat(response.air().stationName()).isEqualTo("종로구");
        verify(air, times(2)).fetchStations();
    }

    /** 테스트에서 시간을 앞으로 돌리는 시계 */
    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void plus(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return WalkIndexService.KST;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}

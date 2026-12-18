package com.petspot.application.walk;

import com.petspot.api.walk.dto.WalkForecastResponse;
import com.petspot.global.error.exception.WalkIndexUnavailableException;
import com.petspot.infrastructure.publicdata.exception.PublicDataException;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient;
import com.petspot.infrastructure.publicdata.walk.AirKoreaClient.Station;
import com.petspot.infrastructure.publicdata.walk.KmaForecastClient;
import com.petspot.infrastructure.publicdata.walk.KmaForecastClient.HourForecast;
import com.petspot.infrastructure.publicdata.walk.KmaGrid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** 산책 예보 (TSK-BE-043) */
class WalkForecastServiceTest {

    private static final double LAT = 37.5665;
    private static final double LNG = 126.9780;
    private static final KmaGrid SEOUL = new KmaGrid(60, 127);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);
    /** 한국 시간 2026-12-09 17:20 → 17시 발표, 오늘 앞 시간은 02시 발표 */
    private static final LocalDateTime NOW = TODAY.atTime(17, 20);
    private static final LocalDateTime BASE = TODAY.atTime(17, 0);
    private static final LocalDateTime MORNING = TODAY.atTime(2, 0);

    private final KmaForecastClient kma = mock(KmaForecastClient.class);
    private final AirKoreaClient air = mock(AirKoreaClient.class);
    private WalkForecastService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(WalkIndexService.KST).toInstant(), ZoneId.of("Asia/Seoul"));
        service = new WalkForecastService(kma, air, new InMemoryWalkCache(clock), clock);
        given(air.fetchStations()).willReturn(List.of(
                new Station("중구", 37.5644, 126.9750, "서울"),
                new Station("부산", 35.1796, 129.0756, "부산")));
    }

    /** from~to일의 0~23시, 맑고 10℃ (오늘은 fromHour시부터) */
    private static Map<LocalDateTime, HourForecast> hours(LocalDate from, int fromHour, LocalDate to) {
        Map<LocalDateTime, HourForecast> map = new TreeMap<>();
        for (LocalDateTime t = from.atTime(fromHour, 0); !t.toLocalDate().isAfter(to); t = t.plusHours(1)) {
            map.put(t, new HourForecast(10.0, 0, 10, 0.0, 2.0, 1));
        }
        return map;
    }

    @Test
    @DisplayName("최근 발표와 오늘 02시 발표를 합쳐 오늘·내일·모레를 만들고, 권역의 미세먼지 예보를 쓴다")
    void mergesForecastsAndAir() {
        Map<LocalDateTime, HourForecast> latest = hours(TODAY, 18, TODAY.plusDays(3));
        // 내일 오후 2~3시 비
        latest.put(TODAY.plusDays(1).atTime(14, 0), new HourForecast(8.0, 1, 80, 2.0, 2.0, 4));
        latest.put(TODAY.plusDays(1).atTime(15, 0), new HourForecast(8.0, 1, 80, 2.0, 2.0, 4));
        given(kma.fetch(SEOUL, BASE)).willReturn(latest);
        given(kma.fetch(SEOUL, MORNING)).willReturn(hours(TODAY, 3, TODAY.plusDays(2)));
        given(air.fetchDustForecast(TODAY)).willReturn(Map.of(
                TODAY, Map.of("서울", 1), TODAY.plusDays(1), Map.of("서울", 3, "부산", 1)));

        WalkForecastResponse response = service.getForecast(LAT, LNG);

        assertThat(response.airRegion()).isEqualTo("서울");
        assertThat(response.forecastBaseTime()).isEqualTo(BASE);
        assertThat(response.days()).extracting(WalkForecastResponse.Day::date)
                .containsExactly(TODAY, TODAY.plusDays(1), TODAY.plusDays(2));

        WalkForecastResponse.Day today = response.days().get(0);
        assertThat(today.hours()).hasSize(21);               // 02시 발표가 03~17시를 채운다
        assertThat(today.score()).isEqualTo(100);
        assertThat(today.bestTime().startHour()).isEqualTo(17); // 지금(17시) 이후만
        assertThat(today.air().gradeLabel()).isEqualTo("좋음");

        WalkForecastResponse.Day tomorrow = response.days().get(1);
        // 미세먼지 나쁨(-35) 전부 + 14·15시 비(-50)
        assertThat(tomorrow.grade()).isEqualTo("BAD");
        assertThat(tomorrow.precipitation()).isEqualTo("비");
        assertThat(tomorrow.maxPrecipitationProbability()).isEqualTo(80);
        assertThat(tomorrow.prep()).containsExactly("짧게 다녀오기", "다녀와서 털 빗기", "우비");

        // 모레는 미세먼지 예보가 아직 없다 (17시 발표 전 등)
        assertThat(response.days().get(2).air()).isNull();
        assertThat(response.partial()).isTrue();
    }

    @Test
    @DisplayName("같은 발표는 다시 부르지 않고, 미세먼지 예보가 실패해도 날씨로만 계산한다. 날씨를 못 받으면 503")
    void cachesAndFailures() {
        given(kma.fetch(SEOUL, BASE)).willReturn(hours(TODAY, 18, TODAY.plusDays(3)));
        given(kma.fetch(SEOUL, MORNING)).willReturn(null);
        given(air.fetchDustForecast(any())).willThrow(new PublicDataException("에어코리아 오류"));

        WalkForecastResponse first = service.getForecast(LAT, LNG);
        service.getForecast(LAT, LNG);

        assertThat(first.partial()).isTrue();
        assertThat(first.days().get(0).hours()).hasSize(6);
        verify(kma, times(1)).fetch(SEOUL, BASE);
        verify(air, times(1)).fetchDustForecast(any());

        KmaGrid busan = KmaGrid.from(35.1796, 129.0756);
        given(kma.fetch(busan, BASE)).willReturn(null);
        given(kma.fetch(busan, BASE.minusHours(3))).willThrow(new PublicDataException("기상청 오류"));
        assertThatThrownBy(() -> service.getForecast(35.1796, 129.0756))
                .isInstanceOf(WalkIndexUnavailableException.class);
    }

    @Test
    @DisplayName("발표 시각: 10분 뒤부터, 02시 전에는 어제 23시")
    void latestBaseTime() {
        assertThat(WalkForecastService.latestBaseTime(TODAY.atTime(17, 9))).isEqualTo(TODAY.atTime(14, 0));
        assertThat(WalkForecastService.latestBaseTime(TODAY.atTime(17, 10))).isEqualTo(TODAY.atTime(17, 0));
        assertThat(WalkForecastService.latestBaseTime(TODAY.atTime(2, 5))).isEqualTo(TODAY.minusDays(1).atTime(23, 0));
        assertThat(WalkForecastService.latestBaseTime(TODAY.atTime(23, 59))).isEqualTo(TODAY.atTime(23, 0));
    }
}

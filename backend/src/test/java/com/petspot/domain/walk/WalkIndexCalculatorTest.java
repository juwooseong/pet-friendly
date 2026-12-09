package com.petspot.domain.walk;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WalkIndexCalculatorTest {

    private static WalkIndexCalculator.Result calc(Double t, Integer pty, Double rn1, Double wsd, Integer air) {
        return WalkIndexCalculator.calculate(new WalkIndexCalculator.Conditions(t, pty, rn1, wsd, air));
    }

    @Test
    @DisplayName("맑고 선선하고 공기 좋으면 100점, 좋음, 이유 없음")
    void perfectDay() {
        WalkIndexCalculator.Result result = calc(15.0, 0, 0.0, 2.0, AirGrade.GOOD);

        assertThat(result.score()).isEqualTo(100);
        assertThat(result.grade()).isEqualTo(WalkGrade.GOOD);
        assertThat(result.reasons()).isEmpty();
    }

    @Test
    @DisplayName("감점을 더하고 이유는 큰 감점부터: 비 -50, 미세먼지 나쁨 -35 → 15점 매우 나쁨")
    void penaltiesAddUpAndReasonsSortedByWeight() {
        WalkIndexCalculator.Result result = calc(15.0, 1, 1.0, 2.0, AirGrade.BAD);

        assertThat(result.score()).isEqualTo(15);
        assertThat(result.grade()).isEqualTo(WalkGrade.VERY_BAD);
        assertThat(result.reasons()).containsExactly("비가 와요.", "미세먼지가 나빠요. 짧게 걷고 와요.");
    }

    @Test
    @DisplayName("등급 경계: 80 좋음, 60 보통, 40 나쁨, 그 아래 매우 나쁨. 0점 아래로 내려가지 않는다")
    void gradeBoundaries() {
        assertThat(calc(27.0, 0, null, null, null).grade()).isEqualTo(WalkGrade.GOOD);       // 80
        assertThat(calc(30.0, 0, null, null, null).grade()).isEqualTo(WalkGrade.NORMAL);     // 60
        assertThat(calc(15.0, 0, null, 14.0, AirGrade.NORMAL).score()).isEqualTo(60);        // -35 -5
        assertThat(calc(33.0, 0, null, null, null).grade()).isEqualTo(WalkGrade.BAD);        // 40
        assertThat(calc(-11.0, 3, 6.0, 15.0, AirGrade.VERY_BAD).score()).isZero();
    }

    @Test
    @DisplayName("강수 형태: 많은 비 -60, 1mm 미만 -30, 빗방울·눈날림 -20. 미세먼지 보통은 이유 없이 -5")
    void precipitationAndQuietAirPenalty() {
        assertThat(calc(15.0, 1, 5.0, null, null).reasons()).containsExactly("비가 많이 와요.");
        assertThat(calc(15.0, 1, 5.0, null, null).score()).isEqualTo(40);
        assertThat(calc(15.0, 1, 0.1, null, null).score()).isEqualTo(70);
        assertThat(calc(15.0, 1, 0.1, null, null).reasons()).containsExactly("비가 조금 와요. 우비를 챙겨요.");
        assertThat(calc(15.0, 7, null, null, null).reasons()).containsExactly("눈이 날려요.");
        assertThat(calc(15.0, 0, null, null, AirGrade.NORMAL).score()).isEqualTo(95);
        assertThat(calc(15.0, 0, null, null, AirGrade.NORMAL).reasons()).isEmpty();
    }

    @Test
    @DisplayName("값이 없는 항목은 감점하지 않는다 (한쪽 API 실패)")
    void missingValuesAreNotPenalized() {
        assertThat(calc(null, null, null, null, AirGrade.BAD).score()).isEqualTo(65);
        assertThat(calc(null, null, null, null, null).score()).isEqualTo(100);
    }

    @Test
    @DisplayName("미세먼지 등급: 받은 등급을 쓰고, 없으면 값으로 계산, 둘 중 나쁜 쪽")
    void airGrade() {
        assertThat(AirGrade.pm10(2, 200)).isEqualTo(2);
        assertThat(AirGrade.pm10(null, 81)).isEqualTo(AirGrade.BAD);
        assertThat(AirGrade.pm25(null, 15)).isEqualTo(AirGrade.GOOD);
        assertThat(AirGrade.pm25(null, 76)).isEqualTo(AirGrade.VERY_BAD);
        assertThat(AirGrade.worse(AirGrade.GOOD, AirGrade.BAD)).isEqualTo(AirGrade.BAD);
        assertThat(AirGrade.worse(null, null)).isNull();
    }
}

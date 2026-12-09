package com.petspot.domain.walk;

import com.petspot.domain.walk.WalkForecastCalculator.Day;
import com.petspot.domain.walk.WalkForecastCalculator.Hour;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 하루 산책 예보 (TSK-BE-043) */
class WalkForecastCalculatorTest {

    /** 0~23시, 기온 10℃·맑음, rainFrom~rainTo시에는 비 1mm */
    private static List<Hour> day(int rainFrom, int rainTo) {
        List<Hour> hours = new ArrayList<>();
        for (int h = 0; h < 24; h++) {
            boolean rain = h >= rainFrom && h <= rainTo;
            hours.add(new Hour(h, 10.0, rain ? 1 : 0, rain ? 80 : 10, rain ? 1.0 : 0.0, 2.0));
        }
        return hours;
    }

    @Test
    @DisplayName("07~21시 평균으로 하루 점수를 내고, 자주 나온 이유와 준비물을 준다")
    void averagesWalkingHours() {
        // 07~21시 15시간 중 12~16시(5시간) 비 1mm(-50): (10*100 + 5*50) / 15 = 83.3
        Day result = WalkForecastCalculator.calculate(day(12, 16), null, 0);

        assertThat(result.score()).isEqualTo(83);
        assertThat(result.grade()).isEqualTo(WalkGrade.GOOD);
        assertThat(result.reasons()).containsExactly("비가 와요.");
        assertThat(result.prep()).containsExactly("우비", "발 닦을 수건");
        assertThat(result.hours()).hasSize(24);
        assertThat(result.hours().get(12).score()).isEqualTo(50);
    }

    @Test
    @DisplayName("좋은 시간은 07~21시 중 점수가 가장 높은 이어진 두 시간, 같으면 이른 쪽. 오늘은 지금 이후에서만 고른다")
    void bestTimeWindow() {
        List<Hour> hours = new ArrayList<>(day(99, 99));
        // 07시만 춥게(-15℃ → -50), 나머지는 같은 점수
        hours.set(7, new Hour(7, -15.0, 0, 0, 0.0, 2.0));

        assertThat(WalkForecastCalculator.calculate(hours, null, 0).best())
                .isEqualTo(new WalkForecastCalculator.BestTime(8, 10, WalkGrade.GOOD));
        // 오늘 15시라면 15~17시
        assertThat(WalkForecastCalculator.calculate(hours, null, 15).best().start()).isEqualTo(15);
        // 산책 시간 예보가 없으면 있는 시간에서 고르고, 그마저 지났으면 null
        assertThat(WalkForecastCalculator.calculate(day(99, 99).subList(0, 5), null, 23).best()).isNull();
    }

    @Test
    @DisplayName("미세먼지 예보 나쁨은 모든 시간에서 감점하고, 소나기는 비로 계산한다")
    void airAndShower() {
        Day dusty = WalkForecastCalculator.calculate(day(99, 99), AirGrade.BAD, 0);
        assertThat(dusty.score()).isEqualTo(65);
        assertThat(dusty.prep()).containsExactly("짧게 다녀오기", "다녀와서 털 빗기");

        List<Hour> shower = List.of(new Hour(14, 20.0, 4, 60, 1.0, 1.0));
        assertThat(WalkForecastCalculator.calculate(shower, null, 0).score()).isEqualTo(50);
    }

    @Test
    @DisplayName("추위·눈이면 옷과 신발, 아무 일 없으면 물과 배변 봉투")
    void prepByWeather() {
        List<Hour> snowyCold = List.of(new Hour(10, -8.0, 3, 50, 0.5, 2.0), new Hour(11, -6.0, 0, 30, 0.0, 2.0));
        assertThat(WalkForecastCalculator.calculate(snowyCold, null, 0).prep())
                .containsExactly("발 보호 신발", "두꺼운 옷");

        assertThat(WalkForecastCalculator.calculate(day(99, 99), null, 0).prep()).containsExactly("물", "배변 봉투");
    }
}

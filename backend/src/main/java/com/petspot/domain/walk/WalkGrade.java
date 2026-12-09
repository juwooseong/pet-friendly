package com.petspot.domain.walk;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 산책 지수 4단계 (TSK-BE-042). 점수 경계는 {@link WalkIndexCalculator} */
@Getter
@RequiredArgsConstructor
public enum WalkGrade {
    GOOD("좋음", "산책하기 좋은 날이에요.", "산책하기 좋은 날이에요."),
    NORMAL("보통", "산책하기 괜찮아요. 아래 내용만 챙겨요.", "산책하기 괜찮아요."),
    BAD("나쁨", "오늘은 짧게 다녀와요.", "짧게 다녀오는 게 좋아요."),
    VERY_BAD("매우 나쁨", "오늘은 실내에서 함께 놀아요.", "실내에서 함께 노는 게 좋아요.");

    private final String label;
    /** 지금 산책 지수의 한 줄 안내 */
    private final String message;
    /** 산책 예보(날짜 앞에 "내일은" 등이 붙는다)의 한 줄 안내 (TSK-BE-043) */
    private final String forecastMessage;

    static WalkGrade fromScore(int score) {
        if (score >= 80) {
            return GOOD;
        }
        if (score >= 60) {
            return NORMAL;
        }
        if (score >= 40) {
            return BAD;
        }
        return VERY_BAD;
    }
}

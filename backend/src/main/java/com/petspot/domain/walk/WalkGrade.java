package com.petspot.domain.walk;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 산책 지수 4단계 (TSK-BE-042). 점수 경계는 {@link WalkIndexCalculator} */
@Getter
@RequiredArgsConstructor
public enum WalkGrade {
    GOOD("좋음", "산책하기 좋은 날이에요."),
    NORMAL("보통", "산책하기 괜찮아요. 아래 내용만 챙겨요."),
    BAD("나쁨", "오늘은 짧게 다녀와요."),
    VERY_BAD("매우 나쁨", "오늘은 실내에서 함께 놀아요.");

    private final String label;
    private final String message;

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

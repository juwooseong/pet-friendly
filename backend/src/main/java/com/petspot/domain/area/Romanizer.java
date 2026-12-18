package com.petspot.domain.area;

/**
 * 시군구 이름 → 영문 slug (TSK-BE-051, ADR-022): 국어의 로마자 표기법을 따르되 주소에 쓰는 만큼만.
 * 받침이 다음 소리로 넘어가는 것(관악 gwanak), ㄹ·ㄴ·ㅁ 앞 소리 바뀜(종로 jongno, 강릉 gangneung, 울릉 ulleung)을 적용하고,
 * 끝의 시·군·구는 -si·-gun·-gu로 뗀다(강남구 gangnam-gu). 같은 이름은 늘 같은 slug — 규칙을 바꾸면 옛 주소를 301로.
 */
public final class Romanizer {

    private static final String[] INITIAL = {"g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h"};
    private static final String[] MEDIAL = {"a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i"};
    /** 받침 (끝소리) */
    private static final String[] FINAL = {"", "k", "k", "k", "n", "n", "n", "t", "l", "k", "m", "l", "l", "l", "p", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t"};
    /** 받침이 다음 모음으로 넘어갈 때 (ㅇ 받침은 그대로 ng) */
    private static final String[] LIAISON = {"", "g", "kk", "ks", "n", "nj", "n", "d", "r", "lg", "lm", "lb", "ls", "lt", "lp", "r", "m", "b", "bs", "s", "ss", "", "j", "ch", "k", "t", "p", ""};

    private static final int INITIAL_NIEUN = 2;
    private static final int INITIAL_RIEUL = 5;
    private static final int INITIAL_MIEUM = 6;
    private static final int INITIAL_IEUNG = 11;
    private static final int FINAL_IEUNG = 21;

    private Romanizer() {
    }

    /** "강남구" → "gangnam-gu", "수원시" → "suwon-si", "가평군" → "gapyeong-gun" */
    public static String sigunguSlug(String name) {
        String suffix = switch (name.charAt(name.length() - 1)) {
            case '시' -> "-si";
            case '군' -> "-gun";
            case '구' -> "-gu";
            default -> "";
        };
        String stem = suffix.isEmpty() ? name : name.substring(0, name.length() - 1);
        return romanize(stem) + suffix;
    }

    static String romanize(String text) {
        StringBuilder sb = new StringBuilder();
        int length = text.length();
        for (int i = 0; i < length; i++) {
            char c = text.charAt(i);
            if (c < 0xAC00 || c > 0xD7A3) {
                sb.append(Character.toLowerCase(c));
                continue;
            }
            int code = c - 0xAC00;
            int initial = code / 588;
            int medial = (code % 588) / 28;
            int fin = code % 28;
            int nextInitial = -1;
            if (i + 1 < length && text.charAt(i + 1) >= 0xAC00 && text.charAt(i + 1) <= 0xD7A3) {
                nextInitial = (text.charAt(i + 1) - 0xAC00) / 588;
            }
            // 앞 글자 받침 때문에 이 글자 첫소리가 바뀐 경우는 앞에서 이미 적었다
            if (i > 0 && sb.length() > 0 && sb.charAt(sb.length() - 1) == '\u0000') {
                sb.setLength(sb.length() - 1);
            } else {
                sb.append(INITIAL[initial]);
            }
            sb.append(MEDIAL[medial]);
            appendFinal(sb, fin, nextInitial);
        }
        return sb.toString();
    }

    /** 받침 + 다음 첫소리. 다음 첫소리를 바꿔 적었으면 끝에 \0 표시를 남겨 다음 글자가 첫소리를 다시 적지 않게 한다 */
    private static void appendFinal(StringBuilder sb, int fin, int nextInitial) {
        if (fin == 0) {
            return;
        }
        String end = FINAL[fin];
        if (nextInitial == INITIAL_IEUNG && fin != FINAL_IEUNG) {
            sb.append(LIAISON[fin]);
            return;
        }
        if (nextInitial == INITIAL_RIEUL) {
            switch (end) {
                case "l", "n" -> sb.append("ll").append('\u0000');
                case "ng", "m" -> sb.append(end).append('n').append('\u0000');
                case "k" -> sb.append("ngn").append('\u0000');
                case "p" -> sb.append("mn").append('\u0000');
                case "t" -> sb.append("nn").append('\u0000');
                default -> sb.append(end);
            }
            return;
        }
        if (nextInitial == INITIAL_NIEUN || nextInitial == INITIAL_MIEUM) {
            switch (end) {
                case "k" -> sb.append("ng");
                case "t" -> sb.append("n");
                case "p" -> sb.append("m");
                case "l" -> sb.append(nextInitial == INITIAL_NIEUN ? "ll\u0000" : "l");
                default -> sb.append(end);
            }
            return;
        }
        sb.append(end);
    }
}

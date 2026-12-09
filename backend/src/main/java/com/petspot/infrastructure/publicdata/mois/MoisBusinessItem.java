package com.petspot.infrastructure.publicdata.mois;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 행정안전부 인허가 조회서비스(동물병원·동물미용업 등) 한 건 (TSK-DATA-018). 필요한 필드만 받는다.
 *
 * @param managementNo 관리번호 (업소 고유값)
 * @param name         사업장명
 * @param statusCode   영업 상태 코드 ({@code 01} 영업/정상, 02 휴업, 03 폐업, 04 취소 등)
 * @param roadAddress  도로명 주소
 * @param lotAddress   지번 주소
 * @param phone        전화번호
 * @param x            좌표 X (EPSG:5174)
 * @param y            좌표 Y (EPSG:5174)
 * @param modifiedAt   최종 수정 시점 ({@code yyyy-MM-dd HH:mm:ss}, 한국 시간)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MoisBusinessItem(
        @JsonProperty("MNG_NO") String managementNo,
        @JsonProperty("BPLC_NM") String name,
        @JsonProperty("SALS_STTS_CD") String statusCode,
        @JsonProperty("ROAD_NM_ADDR") String roadAddress,
        @JsonProperty("LOTNO_ADDR") String lotAddress,
        @JsonProperty("TELNO") String phone,
        @JsonProperty("CRD_INFO_X") String x,
        @JsonProperty("CRD_INFO_Y") String y,
        @JsonProperty("LAST_MDFCN_PNT") String modifiedAt) {

    public static final String STATUS_OPEN = "01";
}

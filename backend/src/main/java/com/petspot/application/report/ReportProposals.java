package com.petspot.application.report;

import com.petspot.api.report.dto.InfoProposalDto;
import com.petspot.api.report.dto.PolicyProposalDto;
import com.petspot.domain.pet.entity.PetSizeCategory;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepositoryImpl;
import com.petspot.domain.report.entity.ReportType;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 제보 값 검사·정리 (TSK-BE-045). 회원이 제보할 때와 관리자가 값을 고쳐 승인할 때(TSK-BE-046) 같은 규칙을 쓴다.
 */
final class ReportProposals {

    private ReportProposals() {
    }

    /**
     * 종류에 맞는 제보 값만 꺼낸다. 값이 하나도 없으면 거절한다. 동물병원·미용은 동반 조건 제보를 받지 않는다.
     */
    static Map<String, Object> of(ReportType type, Place place, PolicyProposalDto policy, InfoProposalDto info) {
        if (type == ReportType.POLICY && PlaceRepositoryImpl.SERVICE_CATEGORIES.contains(place.getCategory())) {
            throw new IllegalArgumentException("동물병원·미용은 연락처·운영시간 또는 폐업만 제보할 수 있어요.");
        }
        Map<String, Object> values = new LinkedHashMap<>();
        switch (type) {
            case POLICY -> putPolicy(values, policy);
            case INFO -> putInfo(values, info);
            case CLOSED -> { /* 값 없이 설명만 */ }
        }
        if (type != ReportType.CLOSED && values.isEmpty()) {
            throw new IllegalArgumentException("바뀐 정보를 하나 이상 적어 주세요.");
        }
        return values;
    }

    private static void putPolicy(Map<String, Object> values, PolicyProposalDto policy) {
        if (policy == null) {
            return;
        }
        if (policy.getAllowedSizes() != null) {
            if (policy.getAllowedSizes().isEmpty() || policy.getAllowedSizes().stream().anyMatch(java.util.Objects::isNull)) {
                throw new IllegalArgumentException("허용 크기를 하나 이상 골라 주세요. 동반을 받지 않게 됐다면 폐업·동반 중단으로 제보해 주세요.");
            }
            // 크기 순서대로, 중복 없이
            values.put("allowedSizes", policy.getAllowedSizes().stream().distinct().sorted().map(PetSizeCategory::name).toList());
        }
        if (policy.getMaxWeightKg() != null) {
            values.put("maxWeightKg", policy.getMaxWeightKg());
        }
        if (policy.getIndoorAllowed() != null) {
            values.put("indoorAllowed", policy.getIndoorAllowed());
        }
        if (policy.getOutdoorAllowed() != null) {
            values.put("outdoorAllowed", policy.getOutdoorAllowed());
        }
        if (policy.getLeashFreeZone() != null) {
            values.put("leashFreeZone", policy.getLeashFreeZone());
        }
    }

    private static void putInfo(Map<String, Object> values, InfoProposalDto info) {
        if (info == null) {
            return;
        }
        if (info.getPhone() != null && !info.getPhone().isBlank()) {
            values.put("phone", info.getPhone().strip());
        }
        if (info.getOperatingHours() != null && !info.getOperatingHours().isBlank()) {
            values.put("operatingHours", info.getOperatingHours().strip());
        }
    }
}

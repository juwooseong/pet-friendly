package com.petspot.infrastructure.publicdata.mois;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 매일 행정안전부 동물병원 동기화 (TSK-DATA-018, ADR-017). TourAPI 배치(03:00)와 다른 API라 한도가 따로다.
 * 영업 중 병원 약 5,500곳 → 하루 약 56번 호출. {@code public-data.mois.batch.enabled=false}(기본값)이면 하지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MoisAnimalHospitalBatch {

    private final MoisAnimalHospitalSyncService syncService;

    @Value("${public-data.mois.batch.enabled:false}")
    private boolean enabled;

    @Scheduled(cron = "${public-data.mois.batch.cron:0 30 3 * * *}", zone = "Asia/Seoul")
    public void run() {
        if (!enabled) {
            return;
        }
        try {
            syncService.syncFromApi(false);
        } catch (Exception e) {
            // 실패하면 아무것도 바꾸지 않는다(한 트랜잭션). 다음 날 다시 받는다
            log.error("[MOIS HOSPITAL SYNC] 실패: {}", e.getMessage());
        }
    }
}

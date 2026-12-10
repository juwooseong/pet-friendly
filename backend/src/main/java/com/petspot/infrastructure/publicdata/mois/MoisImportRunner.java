package com.petspot.infrastructure.publicdata.mois;

import com.petspot.infrastructure.publicdata.kcisa.KcisaHospitalHoursService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Path;
import java.util.List;

/**
 * 행정안전부 동물병원·동물미용을 지금 한 번 동기화하고 끝낸다 (TSK-DATA-018, TSK-DATA-019). {@code mois.import=true}일 때만 등록된다.
 *
 * <p>기본은 <b>dry-run</b>(저장하지 않고 결과 수만 출력), 업종은 기본 둘 다. 문화정보원 CSV를 주면 이어서 병원 진료 시간을 붙인다:
 * <pre>
 * ./gradlew bootRun --args="--spring.profiles.active=local --spring.main.web-application-type=none
 *     --spring.devtools.restart.enabled=false --mois.import=true --mois.import.types=SALON
 *     --mois.import.kcisa-file=D:/data/kcisa.csv --mois.import.dry-run=false"
 * </pre>
 * dry-run은 모든 단계를 한 트랜잭션에서 실행한 뒤 모두 되돌린다(진료 시간 결과도 이번에 받은 병원 기준).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mois.import", havingValue = "true")
public class MoisImportRunner implements ApplicationRunner {

    private final MoisBusinessSyncService syncService;
    private final KcisaHospitalHoursService hoursService;
    private final ConfigurableApplicationContext context;
    private final PlatformTransactionManager transactionManager;

    @Value("${mois.import.dry-run:true}")
    private boolean dryRun;

    @Value("${mois.import.types:HOSPITAL,SALON}")
    private List<MoisBusinessType> types;

    @Value("${mois.import.kcisa-file:}")
    private String kcisaFile;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info("[MOIS IMPORT] 시작: dryRun={}, types={}, kcisaFile={}", dryRun, types, kcisaFile);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            for (MoisBusinessType type : types) {
                log.info("[MOIS IMPORT] {} 동기화: {}", type, syncService.syncFromApi(type, false));
            }
            if (!kcisaFile.isBlank()) {
                try {
                    log.info("[MOIS IMPORT] 병원 진료 시간: {}", hoursService.attachFromFile(Path.of(kcisaFile), false));
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
            if (dryRun) {
                status.setRollbackOnly();
                log.info("[MOIS IMPORT] dry-run: 저장하지 않고 되돌림");
            }
        });
        System.exit(SpringApplication.exit(context, () -> 0));
    }
}

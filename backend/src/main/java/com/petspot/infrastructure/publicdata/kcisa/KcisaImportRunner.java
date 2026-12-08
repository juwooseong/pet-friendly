package com.petspot.infrastructure.publicdata.kcisa;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * 문화정보원 CSV를 한 번 들여오고 끝낸다 (TSK-DATA-016). {@code kcisa.import.file}을 줄 때만 등록된다.
 *
 * <p>기본은 <b>dry-run</b>(저장하지 않고 결과 수만 출력). 실제로 저장하려면 {@code --kcisa.import.dry-run=false}:
 * <pre>
 * ./gradlew bootRun --args="--spring.profiles.active=local --spring.main.web-application-type=none
 *     --spring.devtools.restart.enabled=false
 *     --kcisa.import.file=D:/data/kcisa.csv --kcisa.import.dry-run=false"
 * </pre>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "kcisa.import.file")
public class KcisaImportRunner implements ApplicationRunner {

    private final KcisaPetFacilityImportService importService;
    private final ConfigurableApplicationContext context;

    @Value("${kcisa.import.file}")
    private String file;

    @Value("${kcisa.import.dry-run:true}")
    private boolean dryRun;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info("[KCISA IMPORT] 시작: file={}, dryRun={}", file, dryRun);
        KcisaPetFacilityImportService.ImportResult result = importService.importFile(Path.of(file), dryRun);
        log.info("[KCISA IMPORT] 완료: {}", result);
        System.exit(SpringApplication.exit(context, () -> 0));
    }
}

package com.hasan.eurorate.ecb;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "eurorate.import.enabled", havingValue = "true", matchIfMissing = true)
public class RateImportScheduler {
    private static  final Logger log = LoggerFactory.getLogger(RateImportScheduler.class);
    private final RateImportService importService;

    public RateImportScheduler(RateImportService importService) {
        this.importService = importService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void importOnStartup() {
        runImport("startup");
    }

    private void runImport(String trigger) {
        try{
            int inserted = importService.importLatest();
            log.info("{} imported {} records", trigger, inserted);
        } catch (RuntimeException e) {
            log.error("{} import failed", trigger, e);
        }
    }

    @Scheduled(cron = "${eurorate.import.cron:0 30 16 * * MON-FRI}", zone = "Europe/Berlin")
    public void importDaily() {
        runImport("scheduled");
    }

}

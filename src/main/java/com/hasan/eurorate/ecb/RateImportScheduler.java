package com.hasan.eurorate.ecb;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.function.IntSupplier;

@Component
@ConditionalOnProperty(name = "eurorate.import.enabled", havingValue = "true", matchIfMissing = true)
public class RateImportScheduler {
    private static  final Logger log = LoggerFactory.getLogger(RateImportScheduler.class);
    private final RateImportService importService;
    private final boolean backfillOnStartup;

    public RateImportScheduler(
            RateImportService importService,
            @Value("${eurorate.import.backfill-on-startup:true}") boolean backfillOnStartup
    ) {
        this.importService = importService;
        this.backfillOnStartup = backfillOnStartup;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void importOnStartup() {
        if (backfillOnStartup) {
            runImport("startup-backfill", importService::backfillHistory);
        } else {
            runImport("startup", importService::importLatest);
        }
    }


    private void runImport(String trigger, IntSupplier job) {
        try{
            int inserted = job.getAsInt();
            log.info("{} imported {} records", trigger, inserted);
        } catch (RuntimeException e) {
            log.error("{} import failed", trigger, e);
        }
    }

    @Scheduled(cron = "${eurorate.import.cron:0 30 16 * * MON-FRI}", zone = "Europe/Berlin")
    public void importDaily() {
        runImport("scheduled", importService::importLatest);
    }

}

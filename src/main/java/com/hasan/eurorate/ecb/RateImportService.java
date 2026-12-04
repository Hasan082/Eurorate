package com.hasan.eurorate.ecb;


import com.hasan.eurorate.rate.ExchangeRate;
import com.hasan.eurorate.rate.ExchangeRateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class RateImportService {

    private static final Logger log = LoggerFactory.getLogger(RateImportService.class);

    private final EcbClient ecbClient;
    private final EcbXmlParser parser;
    private final ExchangeRateRepository repository;
    private final Clock clock;


    public RateImportService(EcbClient ecbClient, EcbXmlParser parser, ExchangeRateRepository repository, Clock clock) {
        this.ecbClient = ecbClient;
        this.parser = parser;
        this.repository = repository;
        this.clock = clock;
    }

    public int importLatest() {
        EcbSnapshot snapshot = parser.parse(ecbClient.fetchDailyXml());

        return store(snapshot, Instant.now(clock));
    }

    public  int backfillHistory(){
        List<EcbSnapshot> snapshots = parser.parseAll(ecbClient.fetchLast90DaysXml());
        Instant now = Instant.now(clock);
        int inserted = 0;
        for  (EcbSnapshot snapshot : snapshots) {
            inserted += store(snapshot, now);
        }
        log.info("Backfill finished: {} dates in file, {} rows inserted", snapshots.size(), inserted);
        return inserted;
    }


    private int store(EcbSnapshot snapshot, Instant fetchedAt) {
        if (repository.existsByRateDate(snapshot.date())) {
            log.debug("Rates for {} already stored, skipping", snapshot.date());
            return 0;
        }

        List<ExchangeRate> rows = snapshot.rates().entrySet().stream()
                .map(e -> new ExchangeRate(snapshot.date(), e.getKey(), e.getValue(), fetchedAt)).toList();
        repository.saveAll(rows);
        log.info("Imported {} rates for {}", rows.size(), snapshot.date());
        return rows.size();
    }

}

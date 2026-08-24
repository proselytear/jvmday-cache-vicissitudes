package com.proselyte.cachelab;

import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
class DatabaseProbeService {
    private final JdbcTemplate jdbc;
    private final DatabaseDelayService delays;
    private final DemoStateService state;
    private final DemoMetrics metrics;

    DatabaseProbeService(
            JdbcTemplate jdbc,
            DatabaseDelayService delays,
            DemoStateService state,
            DemoMetrics metrics
    ) {
        this.jdbc = jdbc;
        this.delays = delays;
        this.state = state;
        this.metrics = metrics;
    }

    Dtos.DbProbeDto probe() {
        Instant started = Instant.now();
        Timer.Sample sample = metrics.start();
        delays.delayInJdbcPath(state.productCardDbDelayMs());
        Integer productCount = jdbc.queryForObject("select count(*) from products", Integer.class);
        metrics.dbProbe(sample);
        return new Dtos.DbProbeDto(
                Duration.between(started, Instant.now()).toMillis(),
                productCount == null ? 0 : productCount,
                Instant.now()
        );
    }
}

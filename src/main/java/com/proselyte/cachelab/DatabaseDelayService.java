package com.proselyte.cachelab;

import java.sql.PreparedStatement;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
class DatabaseDelayService {
    private final JdbcTemplate jdbcTemplate;
    private final CacheLabProperties properties;

    DatabaseDelayService(JdbcTemplate jdbcTemplate, CacheLabProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
    }

    void delayInJdbcPath(long millis) {
        if (!properties.demo().enableDbDelay() || millis <= 0) {
            return;
        }
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            try (PreparedStatement statement = connection.prepareStatement("select pg_sleep(?)")) {
                statement.setDouble(1, millis / 1000.0);
                statement.execute();
            }
            return null;
        });
    }
}

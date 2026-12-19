package com.uniconnect;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:flyway_probe;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/test-migration"
})
class FlywayStartupTest {
    @Autowired JdbcTemplate jdbc;

    @Test
    void runsMigrationsAtStartup() {
        assertThat(jdbc.queryForObject("SELECT id FROM migration_probe", Integer.class)).isEqualTo(1);
    }
}

package nl.vlasje24.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
class AwardMigrationTest {

    @Container
    static final MySQLContainer mysql = new MySQLContainer("mysql:8.0");

    @Test
    void migration_addsAwardsToExistingDatabaseAndEnforcesConstraints() {
        var dataSource = new DriverManagerDataSource(
                mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());

        Flyway.configure()
                .dataSource(dataSource)
                .target(MigrationVersion.fromVersion("8"))
                .load()
                .migrate();

        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("INSERT INTO `song` (`song_id`, `title`) VALUES (9001, 'Bestaand nummer')");
        jdbc.update("INSERT INTO `song` (`song_id`, `title`) VALUES (9002, 'Tweede nummer')");
        jdbc.update("INSERT INTO `artist` (`artist_id`, `name`) VALUES (9001, 'Bestaande artiest')");

        Flyway.configure()
                .dataSource(dataSource)
                .load()
                .migrate();

        assertThat(tableExists(jdbc, "award")).isTrue();
        assertThat(tableExists(jdbc, "award_result")).isTrue();

        jdbc.update("""
                INSERT INTO `award` (`award_id`, `award_year`, `name`, `recipient_type`)
                VALUES (9001, 2026, 'Beste nummer', 'SONG')
                """);
        jdbc.update("""
                INSERT INTO `award_result` (`award_result_id`, `award_id`, `place`, `song_id`)
                VALUES (9001, 9001, 1, 9001)
                """);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO `award` (`award_year`, `name`, `recipient_type`)
                VALUES (2026, 'beste nummer', 'SONG')
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO `award_result` (`award_id`, `place`)
                VALUES (9001, 2)
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO `award_result` (`award_id`, `place`, `song_id`, `artist_id`)
                VALUES (9001, 2, 9002, 9001)
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO `award_result` (`award_id`, `place`, `song_id`)
                VALUES (9001, 1, 9002)
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO `award_result` (`award_id`, `place`, `song_id`)
                VALUES (9001, 2, 9001)
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO `award_result` (`award_id`, `place`, `song_id`)
                VALUES (9001, 4, 9002)
                """))
                .isInstanceOf(DataAccessException.class);

        jdbc.update("""
                INSERT INTO `award` (`award_id`, `award_year`, `name`, `recipient_type`)
                VALUES (9002, 2026, 'Beste artiest', 'ARTIST')
                """);
        jdbc.update("""
                INSERT INTO `award_result` (`award_result_id`, `award_id`, `place`, `artist_id`)
                VALUES (9002, 9002, 1, 9001)
                """);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO `award_result` (`award_id`, `place`, `artist_id`)
                VALUES (9002, 2, 9001)
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbc.update("DELETE FROM `song` WHERE `song_id` = 9001"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM `artist` WHERE `artist_id` = 9001"))
                .isInstanceOf(DataAccessException.class);

        jdbc.update("DELETE FROM `award` WHERE `award_id` = 9001");

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM `award_result` WHERE `award_id` = 9001", Integer.class))
                .isZero();
    }

    private boolean tableExists(JdbcTemplate jdbc, String tableName) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) > 0
                FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_name = ?
                """, Boolean.class, tableName);
    }
}

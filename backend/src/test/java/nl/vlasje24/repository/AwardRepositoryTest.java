package nl.vlasje24.repository;

import jakarta.persistence.EntityManager;
import nl.vlasje24.domain.Artist;
import nl.vlasje24.domain.Award;
import nl.vlasje24.domain.AwardRecipientType;
import nl.vlasje24.domain.AwardResult;
import nl.vlasje24.domain.Song;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.autoconfigure.exclude=",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class AwardRepositoryTest {

    @Container
    static final MySQLContainer mysql = new MySQLContainer("mysql:8.0");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.datasource.driver-class-name", mysql::getDriverClassName);
    }

    @Autowired AwardRepository awardRepository;
    @Autowired SongRepository songRepository;
    @Autowired ArtistRepository artistRepository;
    @Autowired EntityManager entityManager;

    @Test
    void findByYear_returnsAwardsByIdAndResultsByPlace() {
        Song firstSong = songRepository.save(new Song("Eerste", null, null));
        Song secondSong = songRepository.save(new Song("Tweede", null, null));
        Song thirdSong = songRepository.save(new Song("Derde", null, null));

        Award firstAward = new Award(2026, "Beste nummer", AwardRecipientType.SONG);
        firstAward.addResult(new AwardResult(firstAward, (byte) 3, thirdSong));
        firstAward.addResult(new AwardResult(firstAward, (byte) 1, firstSong));
        firstAward.addResult(new AwardResult(firstAward, (byte) 2, secondSong));
        awardRepository.save(firstAward);

        Artist artist = artistRepository.save(new Artist("Winnaar"));
        Award secondAward = new Award(2026, "Beste artiest", AwardRecipientType.ARTIST);
        secondAward.addResult(new AwardResult(secondAward, (byte) 1, artist));
        awardRepository.saveAndFlush(secondAward);

        entityManager.clear();

        var awards = awardRepository.findAllByAwardYearOrderByAwardIdAsc(2026);

        assertThat(awards).extracting(Award::getName)
                .containsExactly("Beste nummer", "Beste artiest");
        assertThat(awards.getFirst().getResults())
                .extracting(AwardResult::getPlace)
                .containsExactly((byte) 1, (byte) 2, (byte) 3);
        assertThat(awards.getFirst().getResults())
                .extracting(result -> result.getSong().getTitle())
                .containsExactly("Eerste", "Tweede", "Derde");
        assertThat(awards.get(1).getResults().getFirst().getArtist().getName())
                .isEqualTo("Winnaar");
    }

    @Test
    void distinctYears_areDescendingAndNameChecksCanExcludeCurrentAward() {
        Award award2025 = awardRepository.save(
                new Award(2025, "Beste nummer", AwardRecipientType.SONG));
        Award award2026 = awardRepository.saveAndFlush(
                new Award(2026, "Beste nummer", AwardRecipientType.SONG));

        assertThat(awardRepository.findDistinctAwardYears())
                .containsExactly(2026, 2025);
        assertThat(awardRepository.existsByAwardYearAndName(2026, "beste nummer"))
                .isTrue();
        assertThat(awardRepository.existsByAwardYearAndNameAndAwardIdNot(
                2026, "Beste nummer", award2026.getAwardId()))
                .isFalse();
        assertThat(awardRepository.existsByAwardYearAndNameAndAwardIdNot(
                2026, "Beste nummer", award2025.getAwardId()))
                .isTrue();
    }

    @Test
    void update_canReplaceResultsAtTheSamePlacesAfterOrphansAreFlushed() {
        Song oldSong = songRepository.save(new Song("Oude winnaar", null, null));
        Award award = new Award(2025, "Beste nummer", AwardRecipientType.SONG);
        award.addResult(new AwardResult(award, (byte) 1, oldSong));
        award = awardRepository.saveAndFlush(award);

        Artist newArtist = artistRepository.save(new Artist("Nieuwe winnaar"));
        award.clearResults();
        awardRepository.flush();
        award.update(2026, "Beste artiest", AwardRecipientType.ARTIST);
        award.addResult(new AwardResult(award, (byte) 1, newArtist));
        Integer awardId = awardRepository.saveAndFlush(award).getAwardId();
        entityManager.clear();

        Award updated = awardRepository.findById(awardId).orElseThrow();
        assertThat(updated.getAwardYear()).isEqualTo(2026);
        assertThat(updated.getRecipientType()).isEqualTo(AwardRecipientType.ARTIST);
        assertThat(updated.getResults()).hasSize(1);
        assertThat(updated.getResults().getFirst().getPlace()).isEqualTo((byte) 1);
        assertThat(updated.getResults().getFirst().getSong()).isNull();
        assertThat(updated.getResults().getFirst().getArtist().getName())
                .isEqualTo("Nieuwe winnaar");
    }
}

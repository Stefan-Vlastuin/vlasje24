CREATE TABLE `award` (
    `award_id` INT NOT NULL AUTO_INCREMENT,
    `award_year` INT NOT NULL,
    `name` VARCHAR(100) NOT NULL,
    `recipient_type` VARCHAR(10) NOT NULL,
    PRIMARY KEY (`award_id`),
    CONSTRAINT `uk_award_year_name` UNIQUE (`award_year`, `name`),
    CONSTRAINT `chk_award_recipient_type`
        CHECK (`recipient_type` IN ('SONG', 'ARTIST')),
    INDEX `idx_award_year` (`award_year`)
) ENGINE=InnoDB;

CREATE TABLE `award_result` (
    `award_result_id` INT NOT NULL AUTO_INCREMENT,
    `award_id` INT NOT NULL,
    `place` TINYINT NOT NULL,
    `song_id` INT NULL,
    `artist_id` INT NULL,
    PRIMARY KEY (`award_result_id`),
    CONSTRAINT `uk_award_result_place` UNIQUE (`award_id`, `place`),
    CONSTRAINT `uk_award_result_song` UNIQUE (`award_id`, `song_id`),
    CONSTRAINT `uk_award_result_artist` UNIQUE (`award_id`, `artist_id`),
    CONSTRAINT `chk_award_result_place`
        CHECK (`place` IN (1, 2, 3)),
    CONSTRAINT `chk_award_result_recipient`
        CHECK (
            (`song_id` IS NOT NULL AND `artist_id` IS NULL)
            OR (`song_id` IS NULL AND `artist_id` IS NOT NULL)
        ),
    CONSTRAINT `fk_award_result_award`
        FOREIGN KEY (`award_id`) REFERENCES `award` (`award_id`) ON DELETE CASCADE,
    CONSTRAINT `fk_award_result_song`
        FOREIGN KEY (`song_id`) REFERENCES `song` (`song_id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_award_result_artist`
        FOREIGN KEY (`artist_id`) REFERENCES `artist` (`artist_id`) ON DELETE RESTRICT
) ENGINE=InnoDB;

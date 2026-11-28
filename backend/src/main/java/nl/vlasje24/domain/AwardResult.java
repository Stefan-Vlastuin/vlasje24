package nl.vlasje24.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Objects;

@Entity
@Table(
        name = "award_result",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_award_result_place",
                        columnNames = {"award_id", "place"}),
                @UniqueConstraint(
                        name = "uk_award_result_song",
                        columnNames = {"award_id", "song_id"}),
                @UniqueConstraint(
                        name = "uk_award_result_artist",
                        columnNames = {"award_id", "artist_id"})
        })
@Getter
@NoArgsConstructor
public class AwardResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "award_result_id")
    private Integer awardResultId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "award_id", nullable = false)
    private Award award;

    @Column(nullable = false)
    private Byte place;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "song_id")
    private Song song;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "artist_id")
    private Artist artist;

    public AwardResult(Award award, Byte place, Song song) {
        this.award = Objects.requireNonNull(award);
        this.place = Objects.requireNonNull(place);
        this.song = Objects.requireNonNull(song);
    }

    public AwardResult(Award award, Byte place, Artist artist) {
        this.award = Objects.requireNonNull(award);
        this.place = Objects.requireNonNull(place);
        this.artist = Objects.requireNonNull(artist);
    }
}

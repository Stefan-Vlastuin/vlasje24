package nl.vlasje24.service;

import nl.vlasje24.domain.Artist;
import nl.vlasje24.domain.Award;
import nl.vlasje24.domain.AwardRecipientType;
import nl.vlasje24.domain.AwardResult;
import nl.vlasje24.domain.Song;
import nl.vlasje24.dto.ArtistDto;
import nl.vlasje24.dto.AwardsYearDto;
import nl.vlasje24.dto.SongDto;
import nl.vlasje24.repository.AwardRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AwardServiceTest {

    @Mock AwardRepository awardRepository;
    @Mock SongService songService;

    @InjectMocks AwardService awardService;

    @Test
    void getAwardYears_returnsRepositoryOrder() {
        when(awardRepository.findDistinctAwardYears()).thenReturn(List.of(2026, 2024));

        assertThat(awardService.getAwardYears()).containsExactly(2026, 2024);
    }

    @Test
    void getAwards_yearWithoutAwards_returnsEmptyYearOverview() {
        when(awardRepository.findAllByAwardYearOrderByAwardIdAsc(2025)).thenReturn(List.of());

        AwardsYearDto result = awardService.getAwards(2025);

        assertThat(result.year()).isEqualTo(2025);
        assertThat(result.awards()).isEmpty();
    }

    @Test
    void getAwards_mapsSongsAndArtistsInRepositoryAndPlaceOrder() {
        Song winningSong = mock(Song.class);
        AwardResult songResult = mock(AwardResult.class);
        when(songResult.getPlace()).thenReturn((byte) 1);
        when(songResult.getSong()).thenReturn(winningSong);
        SongDto songDto = new SongDto(
                42, "Voorbeeld", null, null, List.of(new ArtistDto(7, "Zanger")));
        when(songService.toSongDto(winningSong)).thenReturn(songDto);

        Award songAward = mock(Award.class);
        when(songAward.getAwardId()).thenReturn(10);
        when(songAward.getName()).thenReturn("Beste nummer");
        when(songAward.getRecipientType()).thenReturn(AwardRecipientType.SONG);
        when(songAward.getResults()).thenReturn(List.of(songResult));

        Artist secondArtist = mock(Artist.class);
        when(secondArtist.getArtistId()).thenReturn(2);
        when(secondArtist.getName()).thenReturn("Tweede");
        AwardResult secondPlace = mock(AwardResult.class);
        when(secondPlace.getPlace()).thenReturn((byte) 2);
        when(secondPlace.getArtist()).thenReturn(secondArtist);

        Artist thirdArtist = mock(Artist.class);
        when(thirdArtist.getArtistId()).thenReturn(3);
        when(thirdArtist.getName()).thenReturn("Derde");
        AwardResult thirdPlace = mock(AwardResult.class);
        when(thirdPlace.getPlace()).thenReturn((byte) 3);
        when(thirdPlace.getArtist()).thenReturn(thirdArtist);

        Award artistAward = mock(Award.class);
        when(artistAward.getAwardId()).thenReturn(11);
        when(artistAward.getName()).thenReturn("Beste artiesten");
        when(artistAward.getRecipientType()).thenReturn(AwardRecipientType.ARTIST);
        when(artistAward.getResults()).thenReturn(List.of(secondPlace, thirdPlace));

        when(awardRepository.findAllByAwardYearOrderByAwardIdAsc(2026))
                .thenReturn(List.of(songAward, artistAward));

        AwardsYearDto result = awardService.getAwards(2026);

        assertThat(result.awards()).extracting(award -> award.awardId())
                .containsExactly(10, 11);
        assertThat(result.awards().getFirst().results().getFirst().song()).isEqualTo(songDto);
        assertThat(result.awards().getFirst().results().getFirst().artist()).isNull();
        assertThat(result.awards().get(1).results())
                .extracting(item -> item.place())
                .containsExactly((byte) 2, (byte) 3);
        assertThat(result.awards().get(1).results())
                .extracting(item -> item.artist().name())
                .containsExactly("Tweede", "Derde");
        assertThat(result.awards().get(1).results())
                .allSatisfy(item -> assertThat(item.song()).isNull());
        verify(awardRepository).findAllByAwardYearOrderByAwardIdAsc(2026);
    }
}

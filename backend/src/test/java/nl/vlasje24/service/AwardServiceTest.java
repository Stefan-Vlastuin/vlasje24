package nl.vlasje24.service;

import nl.vlasje24.domain.Artist;
import nl.vlasje24.domain.Award;
import nl.vlasje24.domain.AwardRecipientType;
import nl.vlasje24.domain.AwardResult;
import nl.vlasje24.domain.Song;
import nl.vlasje24.dto.ArtistDto;
import nl.vlasje24.dto.AwardDto;
import nl.vlasje24.dto.AwardsYearDto;
import nl.vlasje24.dto.SaveAwardDto;
import nl.vlasje24.dto.SongDto;
import nl.vlasje24.exception.AwardConflictException;
import nl.vlasje24.exception.InvalidAwardException;
import nl.vlasje24.exception.NotFoundException;
import nl.vlasje24.repository.ArtistRepository;
import nl.vlasje24.repository.AwardRepository;
import nl.vlasje24.repository.SongRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AwardServiceTest {

    @Mock AwardRepository awardRepository;
    @Mock SongRepository songRepository;
    @Mock ArtistRepository artistRepository;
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

    @Test
    void createAward_savesTrimmedSongWinnerAtFirstPlace() {
        Song song = new Song("Winnaar", null, null);
        SongDto songDto = new SongDto(42, "Winnaar", null, null, List.of());
        when(songRepository.findById(42)).thenReturn(Optional.of(song));
        when(songService.toSongDto(song)).thenReturn(songDto);
        when(awardRepository.saveAndFlush(any(Award.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AwardDto result = awardService.createAward(new SaveAwardDto(
                2026, "  Beste nummer  ", AwardRecipientType.SONG, List.of(42)));

        ArgumentCaptor<Award> captor = ArgumentCaptor.forClass(Award.class);
        verify(awardRepository).saveAndFlush(captor.capture());
        Award saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Beste nummer");
        assertThat(saved.getResults()).hasSize(1);
        assertThat(saved.getResults().getFirst().getPlace()).isEqualTo((byte) 1);
        assertThat(saved.getResults().getFirst().getSong()).isSameAs(song);
        assertThat(saved.getResults().getFirst().getArtist()).isNull();
        assertThat(result.results().getFirst().song()).isEqualTo(songDto);
    }

    @Test
    void createAward_savesArtistTopThreeInRequestOrder() {
        Artist first = new Artist("Eerste");
        Artist second = new Artist("Tweede");
        Artist third = new Artist("Derde");
        when(artistRepository.findById(3)).thenReturn(Optional.of(first));
        when(artistRepository.findById(1)).thenReturn(Optional.of(second));
        when(artistRepository.findById(2)).thenReturn(Optional.of(third));
        when(awardRepository.saveAndFlush(any(Award.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AwardDto result = awardService.createAward(new SaveAwardDto(
                2026, "Beste artiest", AwardRecipientType.ARTIST, List.of(3, 1, 2)));

        assertThat(result.results()).extracting(item -> item.place())
                .containsExactly((byte) 1, (byte) 2, (byte) 3);
        assertThat(result.results()).extracting(item -> item.artist().name())
                .containsExactly("Eerste", "Tweede", "Derde");
    }

    @Test
    void createAward_rejectsRecipientCountOtherThanOneOrThree() {
        assertThatThrownBy(() -> awardService.createAward(new SaveAwardDto(
                2026, "Geen", AwardRecipientType.SONG, List.of())))
                .isInstanceOf(InvalidAwardException.class);
        assertThatThrownBy(() -> awardService.createAward(new SaveAwardDto(
                2026, "Twee", AwardRecipientType.SONG, List.of(1, 2))))
                .isInstanceOf(InvalidAwardException.class);
        assertThatThrownBy(() -> awardService.createAward(new SaveAwardDto(
                2026, "Vier", AwardRecipientType.SONG, List.of(1, 2, 3, 4))))
                .isInstanceOf(InvalidAwardException.class);

        verifyNoInteractions(songRepository, artistRepository, songService);
        verify(awardRepository, never()).saveAndFlush(any());
    }

    @Test
    void createAward_rejectsDuplicateRecipientIds() {
        assertThatThrownBy(() -> awardService.createAward(new SaveAwardDto(
                2026, "Dubbel", AwardRecipientType.ARTIST, List.of(5, 5, 7))))
                .isInstanceOf(InvalidAwardException.class)
                .hasMessageContaining("maar één plaats");

        verifyNoInteractions(artistRepository);
    }

    @Test
    void createAward_unknownSongReturnsNotFound() {
        when(songRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> awardService.createAward(new SaveAwardDto(
                2026, "Beste nummer", AwardRecipientType.SONG, List.of(99))))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Nummer niet gevonden: 99");

        verify(awardRepository, never()).saveAndFlush(any());
    }

    @Test
    void createAward_unknownArtistReturnsNotFound() {
        when(artistRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> awardService.createAward(new SaveAwardDto(
                2026, "Beste artiest", AwardRecipientType.ARTIST, List.of(99))))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Artiest niet gevonden: 99");
    }

    @Test
    void createAward_duplicateNameInSameYearReturnsConflict() {
        when(awardRepository.existsByAwardYearAndName(2026, "Beste nummer"))
                .thenReturn(true);

        assertThatThrownBy(() -> awardService.createAward(new SaveAwardDto(
                2026, "Beste nummer", AwardRecipientType.SONG, List.of(1))))
                .isInstanceOf(AwardConflictException.class);

        verifyNoInteractions(songRepository);
    }

    @Test
    void createAward_sameNameInAnotherYearIsAllowed() {
        Song song = new Song("Winnaar", null, null);
        when(songRepository.findById(1)).thenReturn(Optional.of(song));
        when(songService.toSongDto(song))
                .thenReturn(new SongDto(1, "Winnaar", null, null, List.of()));
        when(awardRepository.saveAndFlush(any(Award.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        awardService.createAward(new SaveAwardDto(
                2025, "Beste nummer", AwardRecipientType.SONG, List.of(1)));

        verify(awardRepository).existsByAwardYearAndName(2025, "Beste nummer");
        verify(awardRepository).saveAndFlush(any(Award.class));
    }

    @Test
    void createAward_databaseNameRaceIsReportedAsConflict() {
        Song song = new Song("Winnaar", null, null);
        when(songRepository.findById(1)).thenReturn(Optional.of(song));
        when(awardRepository.saveAndFlush(any(Award.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> awardService.createAward(new SaveAwardDto(
                2026, "Beste nummer", AwardRecipientType.SONG, List.of(1))))
                .isInstanceOf(AwardConflictException.class);
    }

    @Test
    void updateAward_replacesOldResultsAndCanChangeRecipientType() {
        Song oldSong = new Song("Oud", null, null);
        Award award = new Award(2025, "Oude naam", AwardRecipientType.SONG);
        award.addResult(new AwardResult(award, (byte) 1, oldSong));
        Artist newArtist = new Artist("Nieuwe winnaar");
        when(awardRepository.findById(7)).thenReturn(Optional.of(award));
        when(artistRepository.findById(12)).thenReturn(Optional.of(newArtist));
        when(awardRepository.saveAndFlush(award)).thenReturn(award);

        AwardDto result = awardService.updateAward(7, new SaveAwardDto(
                2026, "Nieuwe naam", AwardRecipientType.ARTIST, List.of(12)));

        assertThat(award.getAwardYear()).isEqualTo(2026);
        assertThat(award.getName()).isEqualTo("Nieuwe naam");
        assertThat(award.getRecipientType()).isEqualTo(AwardRecipientType.ARTIST);
        assertThat(award.getResults()).hasSize(1);
        assertThat(award.getResults().getFirst().getSong()).isNull();
        assertThat(award.getResults().getFirst().getArtist()).isSameAs(newArtist);
        assertThat(result.results().getFirst().artist().name()).isEqualTo("Nieuwe winnaar");
        verify(awardRepository).flush();
    }

    @Test
    void updateAward_missingAwardReturnsNotFound() {
        when(awardRepository.findById(404)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> awardService.updateAward(404, new SaveAwardDto(
                2026, "Onbekend", AwardRecipientType.SONG, List.of(1))))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Award niet gevonden");
    }

    @Test
    void deleteAward_deletesExistingAward() {
        Award award = new Award(2026, "Beste nummer", AwardRecipientType.SONG);
        when(awardRepository.findById(8)).thenReturn(Optional.of(award));

        awardService.deleteAward(8);

        verify(awardRepository).delete(award);
    }

    @Test
    void deleteAward_missingAwardReturnsNotFound() {
        when(awardRepository.findById(404)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> awardService.deleteAward(404))
                .isInstanceOf(NotFoundException.class);

        verify(awardRepository, never()).delete(any());
    }
}

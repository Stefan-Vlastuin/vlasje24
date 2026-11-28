package nl.vlasje24.service;

import lombok.RequiredArgsConstructor;
import nl.vlasje24.domain.Artist;
import nl.vlasje24.domain.Award;
import nl.vlasje24.domain.AwardRecipientType;
import nl.vlasje24.domain.AwardResult;
import nl.vlasje24.domain.Song;
import nl.vlasje24.dto.ArtistDto;
import nl.vlasje24.dto.AwardDto;
import nl.vlasje24.dto.AwardResultDto;
import nl.vlasje24.dto.AwardsYearDto;
import nl.vlasje24.dto.SaveAwardDto;
import nl.vlasje24.dto.SongDto;
import nl.vlasje24.exception.AwardConflictException;
import nl.vlasje24.exception.InvalidAwardException;
import nl.vlasje24.exception.NotFoundException;
import nl.vlasje24.repository.ArtistRepository;
import nl.vlasje24.repository.AwardRepository;
import nl.vlasje24.repository.SongRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AwardService {

    private final AwardRepository awardRepository;
    private final SongRepository songRepository;
    private final ArtistRepository artistRepository;
    private final SongService songService;

    @Transactional(readOnly = true)
    public List<Integer> getAwardYears() {
        return awardRepository.findDistinctAwardYears();
    }

    @Transactional(readOnly = true)
    public AwardsYearDto getAwards(Integer year) {
        List<AwardDto> awards = awardRepository.findAllByAwardYearOrderByAwardIdAsc(year)
                .stream()
                .map(this::toAwardDto)
                .toList();
        return new AwardsYearDto(year, awards);
    }

    @Transactional
    public AwardDto createAward(SaveAwardDto dto) {
        NormalizedAward input = validateAndNormalize(dto);
        ensureNameAvailable(input.year(), input.name(), null);

        Award award = new Award(input.year(), input.name(), input.recipientType());
        addResults(award, input);
        try {
            return toAwardDto(awardRepository.saveAndFlush(award));
        } catch (DataIntegrityViolationException exception) {
            throw new AwardConflictException();
        }
    }

    @Transactional
    public AwardDto updateAward(Integer awardId, SaveAwardDto dto) {
        NormalizedAward input = validateAndNormalize(dto);
        Award award = awardRepository.findById(awardId)
                .orElseThrow(() -> new NotFoundException("Award niet gevonden"));
        ensureNameAvailable(input.year(), input.name(), awardId);

        List<Song> songs = input.recipientType() == AwardRecipientType.SONG
                ? loadSongs(input.recipientIds())
                : List.of();
        List<Artist> artists = input.recipientType() == AwardRecipientType.ARTIST
                ? loadArtists(input.recipientIds())
                : List.of();

        award.clearResults();
        awardRepository.flush();
        award.update(input.year(), input.name(), input.recipientType());
        addLoadedResults(award, songs, artists);

        try {
            return toAwardDto(awardRepository.saveAndFlush(award));
        } catch (DataIntegrityViolationException exception) {
            throw new AwardConflictException();
        }
    }

    @Transactional
    public void deleteAward(Integer awardId) {
        Award award = awardRepository.findById(awardId)
                .orElseThrow(() -> new NotFoundException("Award niet gevonden"));
        awardRepository.delete(award);
    }

    private NormalizedAward validateAndNormalize(SaveAwardDto dto) {
        if (dto == null) {
            throw new InvalidAwardException("Awardgegevens zijn verplicht");
        }
        if (dto.year() == null || dto.year() < 1900 || dto.year() > 2100) {
            throw new InvalidAwardException("Jaar moet tussen 1900 en 2100 liggen");
        }
        String name = dto.name() == null ? "" : dto.name().trim();
        if (name.isEmpty() || name.length() > 100) {
            throw new InvalidAwardException("Naam is verplicht en mag maximaal 100 tekens bevatten");
        }
        if (dto.recipientType() == null) {
            throw new InvalidAwardException("Ontvangerstype is verplicht");
        }
        List<Integer> recipientIds = dto.recipientIds();
        if (recipientIds == null || (recipientIds.size() != 1 && recipientIds.size() != 3)) {
            throw new InvalidAwardException("Selecteer precies één winnaar of een volledige top 3");
        }
        if (recipientIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new InvalidAwardException("Ontvanger-id's moeten positief zijn");
        }
        Set<Integer> uniqueIds = new HashSet<>(recipientIds);
        if (uniqueIds.size() != recipientIds.size()) {
            throw new InvalidAwardException("Dezelfde ontvanger kan maar één plaats krijgen");
        }
        return new NormalizedAward(dto.year(), name, dto.recipientType(), List.copyOf(recipientIds));
    }

    private void ensureNameAvailable(Integer year, String name, Integer currentAwardId) {
        boolean exists = currentAwardId == null
                ? awardRepository.existsByAwardYearAndName(year, name)
                : awardRepository.existsByAwardYearAndNameAndAwardIdNot(year, name, currentAwardId);
        if (exists) {
            throw new AwardConflictException();
        }
    }

    private void addResults(Award award, NormalizedAward input) {
        List<Song> songs = input.recipientType() == AwardRecipientType.SONG
                ? loadSongs(input.recipientIds())
                : List.of();
        List<Artist> artists = input.recipientType() == AwardRecipientType.ARTIST
                ? loadArtists(input.recipientIds())
                : List.of();
        addLoadedResults(award, songs, artists);
    }

    private List<Song> loadSongs(List<Integer> recipientIds) {
        return recipientIds.stream()
                .map(id -> songRepository.findById(id)
                        .orElseThrow(() -> new NotFoundException("Nummer niet gevonden: " + id)))
                .toList();
    }

    private List<Artist> loadArtists(List<Integer> recipientIds) {
        return recipientIds.stream()
                .map(id -> artistRepository.findById(id)
                        .orElseThrow(() -> new NotFoundException("Artiest niet gevonden: " + id)))
                .toList();
    }

    private void addLoadedResults(Award award, List<Song> songs, List<Artist> artists) {
        for (int i = 0; i < songs.size(); i++) {
            award.addResult(new AwardResult(award, (byte) (i + 1), songs.get(i)));
        }
        for (int i = 0; i < artists.size(); i++) {
            award.addResult(new AwardResult(award, (byte) (i + 1), artists.get(i)));
        }
    }

    private AwardDto toAwardDto(Award award) {
        List<AwardResultDto> results = award.getResults().stream()
                .map(this::toAwardResultDto)
                .toList();
        return new AwardDto(
                award.getAwardId(),
                award.getName(),
                award.getRecipientType(),
                results);
    }

    private AwardResultDto toAwardResultDto(AwardResult result) {
        SongDto song = result.getSong() == null
                ? null
                : songService.toSongDto(result.getSong());
        ArtistDto artist = result.getArtist() == null
                ? null
                : new ArtistDto(result.getArtist().getArtistId(), result.getArtist().getName());
        return new AwardResultDto(result.getPlace(), song, artist);
    }

    private record NormalizedAward(
            Integer year,
            String name,
            AwardRecipientType recipientType,
            List<Integer> recipientIds
    ) {
    }
}

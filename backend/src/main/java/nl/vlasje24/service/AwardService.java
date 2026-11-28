package nl.vlasje24.service;

import lombok.RequiredArgsConstructor;
import nl.vlasje24.domain.Award;
import nl.vlasje24.domain.AwardResult;
import nl.vlasje24.dto.ArtistDto;
import nl.vlasje24.dto.AwardDto;
import nl.vlasje24.dto.AwardResultDto;
import nl.vlasje24.dto.AwardsYearDto;
import nl.vlasje24.dto.SongDto;
import nl.vlasje24.repository.AwardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AwardService {

    private final AwardRepository awardRepository;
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
}

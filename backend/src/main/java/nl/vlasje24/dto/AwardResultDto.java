package nl.vlasje24.dto;

public record AwardResultDto(
        Byte place,
        SongDto song,
        ArtistDto artist
) {}

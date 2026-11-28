package nl.vlasje24.dto;

import java.util.List;

public record AwardsYearDto(
        Integer year,
        List<AwardDto> awards
) {}

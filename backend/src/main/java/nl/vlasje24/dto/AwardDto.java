package nl.vlasje24.dto;

import nl.vlasje24.domain.AwardRecipientType;

import java.util.List;

public record AwardDto(
        Integer awardId,
        String name,
        AwardRecipientType recipientType,
        List<AwardResultDto> results
) {}

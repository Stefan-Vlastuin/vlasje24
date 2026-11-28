package nl.vlasje24.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import nl.vlasje24.domain.AwardRecipientType;

import java.util.List;

public record SaveAwardDto(
        @NotNull(message = "Jaar is verplicht")
        @Min(value = 1900, message = "Jaar moet minimaal 1900 zijn")
        @Max(value = 2100, message = "Jaar mag maximaal 2100 zijn")
        Integer year,

        @NotBlank(message = "Naam is verplicht")
        @Size(max = 100, message = "Naam mag maximaal 100 tekens bevatten")
        String name,

        @NotNull(message = "Ontvangerstype is verplicht")
        AwardRecipientType recipientType,

        @NotNull(message = "Selecteer één winnaar of een top 3")
        @Size(min = 1, max = 3, message = "Selecteer één winnaar of een top 3")
        List<@NotNull(message = "Ontvanger-id is verplicht")
                @Positive(message = "Ontvanger-id moet positief zijn") Integer> recipientIds
) {
    public SaveAwardDto {
        if (name != null) {
            name = name.trim();
        }
    }
}

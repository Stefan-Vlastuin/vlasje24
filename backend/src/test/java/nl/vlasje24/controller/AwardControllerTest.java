package nl.vlasje24.controller;

import nl.vlasje24.config.SecurityConfig;
import nl.vlasje24.domain.AwardRecipientType;
import nl.vlasje24.dto.AwardDto;
import nl.vlasje24.dto.AwardsYearDto;
import nl.vlasje24.security.AppUserDetailsService;
import nl.vlasje24.service.AwardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AwardController.class)
@Import(SecurityConfig.class)
class AwardControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean AwardService awardService;
    @MockitoBean AppUserDetailsService appUserDetailsService;

    @Test
    void years_isPublicAndReturnsNewestYearFirst() throws Exception {
        when(awardService.getAwardYears()).thenReturn(List.of(2026, 2024));

        mockMvc.perform(get("/api/v1/awards/years"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(2026))
                .andExpect(jsonPath("$[1]").value(2024));
    }

    @Test
    void awards_isPublicAndReturnsYearOverview() throws Exception {
        when(awardService.getAwards(2026)).thenReturn(new AwardsYearDto(
                2026,
                List.of(new AwardDto(1, "Beste nummer", AwardRecipientType.SONG, List.of()))));

        mockMvc.perform(get("/api/v1/awards/2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.awards[0].awardId").value(1))
                .andExpect(jsonPath("$.awards[0].name").value("Beste nummer"))
                .andExpect(jsonPath("$.awards[0].recipientType").value("SONG"));
    }

    @Test
    void awards_validYearWithoutAwardsReturnsEmptyList() throws Exception {
        when(awardService.getAwards(2025)).thenReturn(new AwardsYearDto(2025, List.of()));

        mockMvc.perform(get("/api/v1/awards/2025"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2025))
                .andExpect(jsonPath("$.awards").isEmpty());
    }

    @Test
    void awards_rejectsYearOutsideSupportedRange() throws Exception {
        mockMvc.perform(get("/api/v1/awards/1899"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(awardService);
    }

    @Test
    void awards_rejectsNonNumericYear() throws Exception {
        mockMvc.perform(get("/api/v1/awards/niet-een-jaar"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(awardService);
    }
}

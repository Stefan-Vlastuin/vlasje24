package nl.vlasje24.controller;

import nl.vlasje24.config.SecurityConfig;
import nl.vlasje24.domain.AwardRecipientType;
import nl.vlasje24.dto.AwardDto;
import nl.vlasje24.exception.AwardConflictException;
import nl.vlasje24.exception.InvalidAwardException;
import nl.vlasje24.exception.NotFoundException;
import nl.vlasje24.security.AppUserDetailsService;
import nl.vlasje24.service.AwardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminAwardController.class)
@Import(SecurityConfig.class)
class AdminAwardControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockitoBean AwardService awardService;
    @MockitoBean AppUserDetailsService appUserDetailsService;

    @Test
    void createAward_withoutLoginReturns401() throws Exception {
        mockMvc.perform(post("/api/v1/admin/awards")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(awardService);
    }

    @Test
    void createAward_userRoleReturns403() throws Exception {
        mockMvc.perform(post("/api/v1/admin/awards")
                        .with(user("member").roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(awardService);
    }

    @Test
    void createAward_withoutCsrfReturns403() throws Exception {
        mockMvc.perform(post("/api/v1/admin/awards")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(awardService);
    }

    @Test
    void createAward_validRequestReturns201AndServerRepresentation() throws Exception {
        when(awardService.createAward(any())).thenReturn(new AwardDto(
                13, "Beste nummer", AwardRecipientType.SONG, List.of()));

        mockMvc.perform(post("/api/v1/admin/awards")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.awardId").value(13))
                .andExpect(jsonPath("$.name").value("Beste nummer"))
                .andExpect(jsonPath("$.recipientType").value("SONG"));
    }

    @Test
    void createAward_invalidRequestUsesValidationErrorStructure() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "year", 1899,
                "name", "   ",
                "recipientType", "SONG",
                "recipientIds", List.of()));

        mockMvc.perform(post("/api/v1/admin/awards")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors.year").exists())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.recipientIds").exists());

        verifyNoInteractions(awardService);
    }

    @Test
    void createAward_domainValidationReturns400() throws Exception {
        when(awardService.createAward(any()))
                .thenThrow(new InvalidAwardException("Selecteer precies één winnaar of een volledige top 3"));

        mockMvc.perform(post("/api/v1/admin/awards")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void createAward_duplicateNameReturns409() throws Exception {
        when(awardService.createAward(any())).thenThrow(new AwardConflictException());

        mockMvc.perform(post("/api/v1/admin/awards")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AWARD_CONFLICT"));
    }

    @Test
    void updateAward_validRequestReturnsUpdatedRepresentation() throws Exception {
        when(awardService.updateAward(any(), any())).thenReturn(new AwardDto(
                13, "Beste artiest", AwardRecipientType.ARTIST, List.of()));

        String body = objectMapper.writeValueAsString(Map.of(
                "year", 2026,
                "name", "Beste artiest",
                "recipientType", "ARTIST",
                "recipientIds", List.of(4, 5, 6)));
        mockMvc.perform(patch("/api/v1/admin/awards/13")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.awardId").value(13))
                .andExpect(jsonPath("$.recipientType").value("ARTIST"));
    }

    @Test
    void updateAward_missingAwardReturns404() throws Exception {
        when(awardService.updateAward(any(), any()))
                .thenThrow(new NotFoundException("Award niet gevonden"));

        mockMvc.perform(patch("/api/v1/admin/awards/404")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void deleteAward_validRequestReturns204() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/awards/13")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(awardService).deleteAward(13);
    }

    @Test
    void deleteAward_missingAwardReturns404() throws Exception {
        doThrow(new NotFoundException("Award niet gevonden"))
                .when(awardService).deleteAward(404);

        mockMvc.perform(delete("/api/v1/admin/awards/404")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    private String validBody() {
        return objectMapper.writeValueAsString(Map.of(
                "year", 2026,
                "name", "Beste nummer",
                "recipientType", "SONG",
                "recipientIds", List.of(42)));
    }
}

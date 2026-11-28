package nl.vlasje24.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import nl.vlasje24.dto.AwardDto;
import nl.vlasje24.dto.SaveAwardDto;
import nl.vlasje24.service.AwardService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/awards")
@RequiredArgsConstructor
public class AdminAwardController {

    private final AwardService awardService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AwardDto createAward(@Valid @RequestBody SaveAwardDto dto) {
        return awardService.createAward(dto);
    }

    @PatchMapping("/{awardId}")
    public AwardDto updateAward(
            @PathVariable Integer awardId,
            @Valid @RequestBody SaveAwardDto dto) {
        return awardService.updateAward(awardId, dto);
    }

    @DeleteMapping("/{awardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAward(@PathVariable Integer awardId) {
        awardService.deleteAward(awardId);
    }
}

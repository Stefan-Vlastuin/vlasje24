package nl.vlasje24.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import nl.vlasje24.dto.AwardsYearDto;
import nl.vlasje24.service.AwardService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/awards")
@RequiredArgsConstructor
@Validated
public class AwardController {

    private final AwardService awardService;

    @GetMapping("/years")
    public List<Integer> getAwardYears() {
        return awardService.getAwardYears();
    }

    @GetMapping("/{year}")
    public AwardsYearDto getAwards(
            @PathVariable @Min(1900) @Max(2100) Integer year) {
        return awardService.getAwards(year);
    }
}

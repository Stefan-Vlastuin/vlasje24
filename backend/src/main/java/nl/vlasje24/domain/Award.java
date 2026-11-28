package nl.vlasje24.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(
        name = "award",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_award_year_name",
                columnNames = {"award_year", "name"}))
@Getter
@NoArgsConstructor
public class Award {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "award_id")
    private Integer awardId;

    @Column(name = "award_year", nullable = false)
    private Integer awardYear;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_type", nullable = false, length = 10)
    private AwardRecipientType recipientType;

    @OneToMany(mappedBy = "award", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("place ASC")
    private List<AwardResult> results = new ArrayList<>();

    public Award(Integer awardYear, String name, AwardRecipientType recipientType) {
        this.awardYear = Objects.requireNonNull(awardYear);
        this.name = Objects.requireNonNull(name);
        this.recipientType = Objects.requireNonNull(recipientType);
    }

    public void addResult(AwardResult result) {
        AwardResult requiredResult = Objects.requireNonNull(result);
        if (requiredResult.getAward() != this) {
            throw new IllegalArgumentException("Het awardresultaat hoort bij een andere award");
        }
        results.add(requiredResult);
    }

    public void clearResults() {
        results.clear();
    }

    public void update(Integer awardYear, String name, AwardRecipientType recipientType) {
        this.awardYear = Objects.requireNonNull(awardYear);
        this.name = Objects.requireNonNull(name);
        this.recipientType = Objects.requireNonNull(recipientType);
    }
}

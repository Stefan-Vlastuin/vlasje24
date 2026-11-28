package nl.vlasje24.repository;

import nl.vlasje24.domain.Award;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AwardRepository extends JpaRepository<Award, Integer> {

    @EntityGraph(attributePaths = {"results", "results.song", "results.artist"})
    List<Award> findAllByAwardYearOrderByAwardIdAsc(Integer awardYear);

    @Query("SELECT DISTINCT award.awardYear FROM Award award ORDER BY award.awardYear DESC")
    List<Integer> findDistinctAwardYears();

    boolean existsByAwardYearAndName(Integer awardYear, String name);

    boolean existsByAwardYearAndNameAndAwardIdNot(
            Integer awardYear, String name, Integer awardId);
}

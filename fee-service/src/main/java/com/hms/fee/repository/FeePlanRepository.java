package com.hms.fee.repository;

import com.hms.fee.entity.FeePlan;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeePlanRepository extends JpaRepository<FeePlan, Long> {

    boolean existsByNameIgnoreCase(String name);

    List<FeePlan> findByActiveTrueOrderByDurationMonthsAsc();

    List<FeePlan> findAllByOrderByDurationMonthsAsc();
}

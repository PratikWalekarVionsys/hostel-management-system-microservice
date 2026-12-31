package com.hms.fee.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.fee.dto.CreateFeePlanRequest;
import com.hms.fee.dto.FeePlanResponse;
import com.hms.fee.dto.UpdateFeePlanRequest;
import com.hms.fee.entity.FeePlan;
import com.hms.fee.entity.PlanDuration;
import com.hms.fee.repository.FeePlanRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class FeePlanServiceTest {

    @Mock
    private FeePlanRepository feePlanRepository;

    @InjectMocks
    private FeePlanService feePlanService;

    @Test
    void createPlan_shouldDeriveDurationMonthsAndSave() {
        CreateFeePlanRequest request = new CreateFeePlanRequest(
            "Annual Saver", PlanDuration.YEARLY, new BigDecimal("60000.00"), new BigDecimal("15.00"), "15% off yearly"
        );
        when(feePlanRepository.existsByNameIgnoreCase("Annual Saver")).thenReturn(false);
        when(feePlanRepository.save(any(FeePlan.class))).thenAnswer(inv -> {
            FeePlan saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        FeePlanResponse response = feePlanService.createPlan(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.duration()).isEqualTo(PlanDuration.YEARLY);
        assertThat(response.durationMonths()).isEqualTo(12);
        assertThat(response.basePrice()).isEqualByComparingTo("60000.00");
        assertThat(response.discountPercent()).isEqualByComparingTo("15.00");
        assertThat(response.discountAmount()).isEqualByComparingTo("9000.00");
        assertThat(response.finalPrice()).isEqualByComparingTo("51000.00");
        assertThat(response.active()).isTrue();
    }

    @Test
    void createPlan_shouldThrowConflict_whenNameAlreadyExists() {
        CreateFeePlanRequest request = new CreateFeePlanRequest(
            "Annual Saver", PlanDuration.YEARLY, new BigDecimal("60000.00"), new BigDecimal("15.00"), null
        );
        when(feePlanRepository.existsByNameIgnoreCase("Annual Saver")).thenReturn(true);

        assertThatThrownBy(() -> feePlanService.createPlan(request))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void updatePlan_shouldUpdateDiscountAndActiveStatus() {
        FeePlan plan = new FeePlan();
        ReflectionTestUtils.setField(plan, "id", 2L);
        plan.setName("6 Month Plan");
        plan.setDuration(PlanDuration.SIX_MONTHS);
        plan.setDiscountPercent(new BigDecimal("10.00"));
        plan.setActive(true);

        when(feePlanRepository.findById(2L)).thenReturn(Optional.of(plan));
        when(feePlanRepository.save(any(FeePlan.class))).thenAnswer(inv -> inv.getArgument(0));

        FeePlanResponse updated = feePlanService.updatePlan(
            2L, new UpdateFeePlanRequest(null, new BigDecimal("30000.00"), new BigDecimal("12.50"), "Updated", false)
        );

        assertThat(updated.discountPercent()).isEqualByComparingTo("12.50");
        assertThat(updated.finalPrice()).isEqualByComparingTo("26250.00");
        assertThat(updated.active()).isFalse();
        assertThat(updated.durationMonths()).isEqualTo(6);
    }

    @Test
    void getActivePlanOrThrow_shouldThrowConflict_whenPlanInactive() {
        FeePlan plan = new FeePlan();
        ReflectionTestUtils.setField(plan, "id", 3L);
        plan.setActive(false);
        when(feePlanRepository.findById(3L)).thenReturn(Optional.of(plan));

        assertThatThrownBy(() -> feePlanService.getActivePlanOrThrow(3L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void getActivePlanOrThrow_shouldThrowNotFound_whenMissing() {
        when(feePlanRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> feePlanService.getActivePlanOrThrow(99L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
    }
}

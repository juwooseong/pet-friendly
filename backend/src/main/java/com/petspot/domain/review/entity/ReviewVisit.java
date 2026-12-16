package com.petspot.domain.review.entity;

import com.petspot.domain.pet.entity.Pet;
import com.petspot.domain.pet.entity.PetSizeCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * "같이 다녀왔어요" 기록 (TSK-BE-044, ADR-018).
 * 반려동물의 크기·체중은 기록한 때의 값으로 남긴다. 나중에 반려동물 체중이 바뀌거나 지워져도 기록은 그대로다.
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewVisit {

    @Enumerated(EnumType.STRING)
    @Column(name = "visit_pet_size", length = 20)
    private PetSizeCategory petSize;

    @Column(name = "visit_pet_weight_kg", precision = 4, scale = 1)
    private BigDecimal petWeightKg;

    @Enumerated(EnumType.STRING)
    @Column(name = "visit_indoor", length = 10)
    private VisitIndoor indoor;

    private ReviewVisit(PetSizeCategory petSize, BigDecimal petWeightKg, VisitIndoor indoor) {
        this.petSize = Objects.requireNonNull(petSize);
        this.petWeightKg = Objects.requireNonNull(petWeightKg);
        this.indoor = Objects.requireNonNull(indoor);
    }

    /** 반려동물의 지금 크기·체중으로 기록을 만든다. 실내 여부를 고르지 않으면 "모름" */
    public static ReviewVisit of(Pet pet, VisitIndoor indoor) {
        return new ReviewVisit(pet.getSizeCategory(), pet.getWeightKg(), indoor != null ? indoor : VisitIndoor.UNKNOWN);
    }
}

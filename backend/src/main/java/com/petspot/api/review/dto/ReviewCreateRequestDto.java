package com.petspot.api.review.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 장소 리뷰 등록 요청 DTO
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewCreateRequestDto {

    @NotNull(message = "장소 ID는 필수 입력값입니다.")
    @Schema(description = "리뷰 대상 장소 ID", example = "7c9e6679-7425-40de-944b-e07fc1f90ae7")
    private UUID placeId;

    @NotNull(message = "평점은 필수 입력값입니다.")
    @Min(value = 1, message = "평점은 최소 1점 이상이어야 합니다.")
    @Max(value = 5, message = "평점은 최대 5점 이하이어야 합니다.")
    @Schema(description = "평점 (1~5)", example = "4")
    private Integer rating;

    @NotBlank(message = "리뷰 내용은 필수 입력값입니다.")
    @Size(max = 1000, message = "리뷰 내용은 최대 1000자까지 입력 가능합니다.")
    @Schema(description = "리뷰 내용 (최대 1000자)", example = "대형견도 편하게 쉴 수 있는 넓은 테라스가 좋았어요.")
    private String content;

    @Size(max = 1000, message = "이미지 URL은 최대 1000자까지 입력 가능합니다.")
    @Schema(description = "리뷰 사진 주소 (선택). POST /api/v1/review-images로 올려 받은 imageUrl만 가능", example = "/api/v1/review-images/3f2a1c4e8b7d4e219a6f1c2b3d4e5f60.jpg")
    private String imageUrl;

    @Valid
    @Schema(description = "같이 다녀왔어요 기록 (선택, TSK-BE-044)", nullable = true)
    private ReviewVisitRequestDto visit;
}

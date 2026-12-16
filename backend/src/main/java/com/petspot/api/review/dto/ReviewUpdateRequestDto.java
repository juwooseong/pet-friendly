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

/**
 * 장소 리뷰 수정 요청 DTO
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewUpdateRequestDto {

    @NotNull(message = "평점은 필수 입력값입니다.")
    @Min(value = 1, message = "평점은 최소 1점 이상이어야 합니다.")
    @Max(value = 5, message = "평점은 최대 5점 이하이어야 합니다.")
    @Schema(description = "평점 (1~5)", example = "5")
    private Integer rating;

    @NotBlank(message = "리뷰 내용은 필수 입력값입니다.")
    @Size(max = 1000, message = "리뷰 내용은 최대 1000자까지 입력 가능합니다.")
    @Schema(description = "리뷰 내용 (최대 1000자)", example = "재방문했는데 여전히 친절했어요.")
    private String content;

    @Size(max = 1000, message = "이미지 URL은 최대 1000자까지 입력 가능합니다.")
    @Schema(description = "리뷰 사진 주소 (선택). POST /api/v1/review-images로 올려 받은 imageUrl만 가능, 빈 문자열이면 사진 삭제, 생략하면 그대로", example = "/api/v1/review-images/3f2a1c4e8b7d4e219a6f1c2b3d4e5f60.jpg")
    private String imageUrl;

    @Valid
    @Schema(description = "같이 다녀왔어요 기록 (선택, TSK-BE-044). 주면 새로 저장(반려동물의 지금 크기·체중), 생략하면 그대로", nullable = true)
    private ReviewVisitRequestDto visit;

    @Schema(description = "true면 같이 다녀왔어요 기록을 지운다. visit과 함께 줄 수 없다", example = "false", nullable = true)
    private Boolean removeVisit;
}

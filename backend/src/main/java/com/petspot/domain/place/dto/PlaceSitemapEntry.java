package com.petspot.domain.place.dto;

import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * 사이트맵에 넣을 장소 한 줄 - 상세 주소(/place/{id})와 마지막 수정 시각만 읽는다
 */
public record PlaceSitemapEntry(UUID id, ZonedDateTime updatedAt) {
}

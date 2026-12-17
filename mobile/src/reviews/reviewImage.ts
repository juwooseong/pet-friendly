import { File } from 'expo-file-system';
import { ImageManipulator, SaveFormat } from 'expo-image-manipulator';
import * as ImagePicker from 'expo-image-picker';
import { api } from '@/api/client';
import type { ReviewImageUpload } from '@/types/review';

/**
 * 리뷰 사진 1장 (TSK-APP-006, 웹 utils/reviewImage.ts와 같은 한도).
 * 휴대폰 사진(수 MB)을 긴 변 1600px JPEG로 줄여 올린다. 새로 그린 그림이라 촬영 위치(GPS) 같은 부가 정보는
 * 따라가지 않는다. 서버(ReviewImageService)도 같은 한도로 다시 줄이고 썸네일을 만든다.
 */
export const REVIEW_IMAGE_MAX_EDGE = 1600;
const JPEG_QUALITY = 0.85;

export interface PickedImage {
  uri: string;
  width: number;
  height: number;
}

/** 사진첩에서 한 장 고르기. 취소하면 null (안드로이드 사진 선택기는 권한을 묻지 않는다) */
export async function pickReviewImage(): Promise<PickedImage | null> {
  const result = await ImagePicker.launchImageLibraryAsync({ mediaTypes: ['images'], quality: 1 });
  if (result.canceled || !result.assets?.[0]) return null;
  const { uri, width, height } = result.assets[0];
  return { uri, width, height };
}

/** 긴 변 1600px 이하 JPEG로 줄인 파일 주소 (읽을 때부터 줄여 메모리를 아낀다, 회전 정보는 반영) */
export async function shrinkReviewImage(uri: string): Promise<string> {
  const image = await ImageManipulator.manipulate(uri, {
    maxWidth: REVIEW_IMAGE_MAX_EDGE,
    maxHeight: REVIEW_IMAGE_MAX_EDGE,
  }).renderAsync();
  const saved = await image.saveAsync({ compress: JPEG_QUALITY, format: SaveFormat.JPEG });
  return saved.uri;
}

/** 줄여서 올리고 받은 주소 (리뷰 등록·수정 요청의 imageUrl) */
export async function uploadReviewImage(uri: string): Promise<ReviewImageUpload> {
  const file = await shrinkReviewImage(uri);
  const form = new FormData();
  // Expo의 fetch는 RN식 { uri, name, type } 첨부를 보내지 못한다 → 파일 내용을 읽는 expo-file-system File로 붙인다
  form.append('file', new File(file) as unknown as Blob);
  return api.upload<ReviewImageUpload>('/review-images', form);
}

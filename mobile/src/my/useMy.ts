import { api } from '@/api/client';
import { useSession } from '@/auth/useSession';
import { favoritesChanged, petsChanged, reportsChanged, reviewsChanged } from '@/data/changeSignal';
import { useApiData } from '@/data/useApiData';
import type { Pet, SizeCategory } from '@/types/place';
import type { PlaceReport } from '@/types/report';

/** 마이 (TSK-APP-007): 요약·반려동물·즐겨찾기·내 제보 */

function useUserKey(): string | null {
  const session = useSession();
  return session && !session.requiresPasswordChange ? session.user.id : null;
}

/** GET /users/me (MyPageResponseDto) */
export interface MySummary {
  userId: string;
  email: string;
  nickname: string;
  avatarUrl: string | null;
  representativePet: { petId: string; petName: string; breed: string; weightKg: number; sizeCategory: SizeCategory } | null;
  petCount: number;
  favoriteCount: number;
  reviewCount: number;
}

/** 마이 요약: 반려동물·즐겨찾기·리뷰가 바뀌면 다시 받는다 */
export function useMySummary() {
  const version =
    petsChanged.useVersion() + favoritesChanged.useVersion() + reviewsChanged.useVersion();
  return useApiData<MySummary>(useUserKey(), '/users/me', version, '내 정보를 불러오지 못했어요.');
}

export function usePets() {
  const result = useApiData<Pet[]>(useUserKey(), '/pets', petsChanged.useVersion(), '반려동물 목록을 불러오지 못했어요.');
  return { ...result, pets: result.data ?? [] };
}

/** GET /users/me/favorites 한 칸 (FavoriteResponseDto) */
export interface Favorite {
  favoriteId: string;
  placeId: string;
  placeName: string;
  category: string;
  categoryName: string | null;
  address: string | null;
  imageUrl: string | null;
  imageCopyrightType: string | null;
  rating: number | null;
  reviewCount: number | null;
  createdAt: string;
  reviewImageUrl: string | null;
  reviewThumbnailUrl: string | null;
}

export function useFavorites() {
  const result = useApiData<Favorite[]>(
    useUserKey(),
    '/users/me/favorites',
    favoritesChanged.useVersion(),
    '즐겨찾기를 불러오지 못했어요.'
  );
  return { ...result, favorites: result.data ?? [] };
}

export async function removeFavorite(placeId: string) {
  await api.delete(`/favorites/${placeId}`);
  favoritesChanged.notify();
}

export function useMyReports() {
  const result = useApiData<PlaceReport[]>(
    useUserKey(),
    '/users/me/reports',
    reportsChanged.useVersion(),
    '내 제보를 불러오지 못했어요.'
  );
  return { ...result, reports: result.data ?? [] };
}

/** 대표 반려동물 지정 (검색 크기 기본값·리뷰 같이 다녀왔어요에 쓰인다) */
export async function setRepresentativePet(petId: string) {
  await api.patch(`/pets/${petId}/representative`);
  petsChanged.notify();
}

export async function deletePet(petId: string) {
  await api.delete(`/pets/${petId}`);
  petsChanged.notify();
}

import { useEffect, useState } from 'react';
import { api } from '@/api/client';
import { useSession } from '@/auth/useSession';
import { petsChanged } from '@/data/changeSignal';
import type { Pet } from '@/types/place';

/** 로그인했으면 내 반려동물 목록 (등록·수정하면 다시 받는다). 로그인하지 않았거나 아직 못 받았으면 null */
export function useMyPets(): Pet[] | null {
  const version = petsChanged.useVersion();
  const session = useSession();
  const userId = session && !session.requiresPasswordChange ? session.user.id : null;
  const [result, setResult] = useState<{ userId: string; pets: Pet[] } | null>(null);

  useEffect(() => {
    if (!userId) return;
    let cancelled = false;
    api
      .get<Pet[]>('/pets')
      .then((pets) => {
        if (!cancelled) setResult({ userId, pets: Array.isArray(pets) ? pets : [] });
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [userId, version]);

  return userId && result?.userId === userId ? result.pets : null;
}

/** 대표 반려동물 (없으면 첫 번째) */
export function representativeOf(pets: Pet[] | null): Pet | null {
  return pets?.find((p) => p.representative) ?? pets?.[0] ?? null;
}

/**
 * 로그인했으면 대표 반려동물. 검색 크기 필터 기본값으로 쓴다 (웹 검색과 같음).
 * 못 받으면 null - 크기 필터는 비워 둔다.
 */
export function useRepresentativePet(): Pet | null {
  return representativeOf(useMyPets());
}

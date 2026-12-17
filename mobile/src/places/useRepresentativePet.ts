import { useEffect, useState } from 'react';
import { api } from '@/api/client';
import { useSession } from '@/auth/useSession';
import type { Pet } from '@/types/place';

/**
 * 로그인했으면 대표 반려동물 (없으면 첫 번째). 검색 크기 필터 기본값으로 쓴다 (웹 검색과 같음).
 * 못 받으면 null - 크기 필터는 비워 둔다.
 */
export function useRepresentativePet(): Pet | null {
  const session = useSession();
  const userId = session && !session.requiresPasswordChange ? session.user.id : null;
  const [result, setResult] = useState<{ userId: string; pet: Pet | null } | null>(null);

  useEffect(() => {
    if (!userId) return;
    let cancelled = false;
    api
      .get<Pet[]>('/pets')
      .then((pets) => {
        if (!cancelled) setResult({ userId, pet: pets.find((p) => p.representative) ?? pets[0] ?? null });
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [userId]);

  return userId && result?.userId === userId ? result.pet : null;
}

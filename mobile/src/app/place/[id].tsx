import { Stack, useLocalSearchParams } from 'expo-router';
import { ComingSoon } from '@/components/ComingSoon';

/** 장소 상세 자리 (TSK-APP-003에서 목록과 연결, 내용은 TSK-APP-004) */
export default function PlaceDetailScreen() {
  const { name } = useLocalSearchParams<{ id: string; name?: string }>();
  return (
    <>
      <Stack.Screen options={{ title: name ?? '장소' }} />
      <ComingSoon title={name ?? '장소 상세'} task="TSK-APP-004" />
    </>
  );
}

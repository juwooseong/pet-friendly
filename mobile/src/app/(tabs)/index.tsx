import { useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text, View } from 'react-native';
import { ApiError, api } from '@/api/client';
import { API_BASE_URL } from '@/config';
import { colors } from '@/theme/colors';
import type { PageResponse } from '@/types/api';

type Status = { state: 'loading' } | { state: 'ok'; total: number } | { state: 'error'; message: string };

/**
 * 홈 (TSK-APP-001: 서버 연결 확인용). 동반 장소 수를 불러와 API 연결을 보여 준다.
 * 추천·산책 예보 등 실제 홈은 TSK-APP-003·008에서 만든다.
 */
export default function HomeScreen() {
  const [status, setStatus] = useState<Status>({ state: 'loading' });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    api
      .get<PageResponse<unknown>>('/places/search', { size: 1 }, controller.signal)
      .then((page) => setStatus({ state: 'ok', total: page.totalElements }))
      .catch((err) => {
        if ((err as Error)?.name === 'AbortError') return;
        setStatus({ state: 'error', message: err instanceof ApiError ? err.message : '알 수 없는 오류가 났어요.' });
      });
    return () => controller.abort();
  }, [attempt]);

  return (
    <View style={styles.container}>
      <Text style={styles.title}>헛걸음 없는 반려동물 여행</Text>
      <View style={styles.card} testID="api-status">
        {status.state === 'loading' && <ActivityIndicator color={colors.amber500} />}
        {status.state === 'ok' && (
          <Text style={styles.ok}>함께 갈 수 있는 곳 {status.total.toLocaleString('ko-KR')}곳</Text>
        )}
        {status.state === 'error' && (
          <>
            <Text style={styles.error}>{status.message}</Text>
            <Pressable style={styles.retry} onPress={() => {
                setStatus({ state: 'loading' });
                setAttempt((n) => n + 1);
              }} accessibilityRole="button">
              <Text style={styles.retryText}>다시 시도</Text>
            </Pressable>
          </>
        )}
      </View>
      <Text style={styles.server}>서버: {API_BASE_URL}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, padding: 24, gap: 16, justifyContent: 'center', backgroundColor: colors.cream50 },
  title: { fontSize: 22, fontWeight: '800', color: colors.stone800, textAlign: 'center' },
  card: {
    backgroundColor: colors.white,
    borderRadius: 24,
    borderWidth: 1,
    borderColor: colors.stone100,
    padding: 20,
    alignItems: 'center',
    gap: 12,
  },
  ok: { fontSize: 18, fontWeight: '800', color: colors.mint700 },
  error: { fontSize: 14, color: colors.rose500, textAlign: 'center' },
  retry: { backgroundColor: colors.amber500, borderRadius: 12, paddingHorizontal: 16, paddingVertical: 8 },
  retryText: { color: colors.white, fontWeight: '700' },
  server: { fontSize: 11, color: colors.stone400, textAlign: 'center' },
});

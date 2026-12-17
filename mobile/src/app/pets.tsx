import Ionicons from '@expo/vector-icons/Ionicons';
import { router, Stack } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator, Alert, FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { errorMessage } from '@/data/useApiData';
import { PrimaryButton } from '@/components/form';
import { genderLabel } from '@/my/petRules';
import { deletePet, setRepresentativePet, usePets } from '@/my/useMy';
import { sizeLabel } from '@/places/format';
import { colors } from '@/theme/colors';
import type { Pet } from '@/types/place';

/**
 * 반려동물 (TSK-APP-007, 웹 /mypage/pets): 목록, 등록·수정, 대표 지정, 삭제.
 * 대표 반려동물의 크기가 검색 크기 기본값, 리뷰 "같이 다녀왔어요" 기본값이 된다.
 */
export default function PetsScreen() {
  const insets = useSafeAreaInsets();
  const { pets, error, loading, retry } = usePets();
  const [busyId, setBusyId] = useState<string | null>(null);
  const [actionError, setActionError] = useState('');

  const run = async (pet: Pet, action: () => Promise<void>, fallback: string) => {
    setBusyId(pet.id);
    setActionError('');
    try {
      await action();
    } catch (err) {
      setActionError(errorMessage(err, fallback));
    } finally {
      setBusyId(null);
    }
  };

  const confirmDelete = (pet: Pet) => {
    Alert.alert('반려동물 삭제', `${pet.name}을(를) 목록에서 지울까요?`, [
      { text: '취소', style: 'cancel' },
      {
        text: '삭제',
        style: 'destructive',
        onPress: () => run(pet, () => deletePet(pet.id), '반려동물을 지우지 못했어요.'),
      },
    ]);
  };

  return (
    <>
      <Stack.Screen options={{ title: '반려동물' }} />
      {loading ? (
        <View style={styles.center}>
          <ActivityIndicator color={colors.amber500} />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <Text style={styles.error}>{error}</Text>
          <PrimaryButton title="다시 시도" onPress={retry} />
        </View>
      ) : (
        <FlatList
          style={styles.screen}
          contentContainerStyle={[styles.list, { paddingBottom: insets.bottom + 24 }]}
          data={pets}
          keyExtractor={(pet) => pet.id}
          ListHeaderComponent={
            <View style={styles.header}>
              <PrimaryButton title="반려동물 등록" onPress={() => router.push('/pet-form')} />
              <Text style={styles.hint}>대표 반려동물의 크기로 검색하고, 리뷰의 ‘같이 다녀왔어요’에 미리 골라 둬요.</Text>
              {actionError ? <Text style={styles.error}>{actionError}</Text> : null}
            </View>
          }
          ListEmptyComponent={
            <View style={styles.empty}>
              <Ionicons name="paw" size={32} color={colors.amber500} />
              <Text style={styles.emptyTitle}>아직 등록한 반려동물이 없어요</Text>
              <Text style={styles.emptyText}>등록하면 우리 아이 크기에 맞는 곳을 먼저 찾아 드려요.</Text>
            </View>
          }
          renderItem={({ item }) => (
            <View style={styles.card} testID={`pet-${item.id}`}>
              <View style={styles.cardHead}>
                <Text style={styles.name}>{item.name}</Text>
                {item.representative ? (
                  <View style={styles.badge}>
                    <Text style={styles.badgeText}>대표</Text>
                  </View>
                ) : null}
              </View>
              <Text style={styles.detail}>
                {item.breed} · {genderLabel(item.gender)} · {item.weightKg}kg · {sizeLabel(item.sizeCategory)}
                {item.neutered ? ' · 중성화' : ''}
              </Text>
              <Text style={styles.sub}>{item.birthDate ? `생일 ${item.birthDate}` : '생년월일 미등록'}</Text>
              <View style={styles.cardActions}>
                {!item.representative ? (
                  <CardButton
                    label="대표로 지정"
                    disabled={busyId === item.id}
                    onPress={() => run(item, () => setRepresentativePet(item.id), '대표로 지정하지 못했어요.')}
                  />
                ) : null}
                <CardButton
                  label="수정"
                  disabled={busyId === item.id}
                  onPress={() => router.push({ pathname: '/pet-form', params: { petId: item.id } })}
                />
                <CardButton label="삭제" tone="danger" disabled={busyId === item.id} onPress={() => confirmDelete(item)} />
              </View>
            </View>
          )}
        />
      )}
    </>
  );
}

function CardButton({
  label,
  onPress,
  disabled,
  tone,
}: {
  label: string;
  onPress: () => void;
  disabled?: boolean;
  tone?: 'danger';
}) {
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled}
      accessibilityRole="button"
      hitSlop={6}
      style={({ pressed }) => [styles.cardButton, pressed && styles.pressed, disabled && styles.disabled]}
    >
      <Text style={[styles.cardButtonText, tone === 'danger' && styles.danger]}>{label}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.cream50 },
  list: { padding: 16, gap: 12 },
  center: { flex: 1, alignItems: 'stretch', justifyContent: 'center', gap: 14, padding: 24, backgroundColor: colors.cream50 },
  header: { gap: 8, marginBottom: 4 },
  hint: { fontSize: 12, lineHeight: 18, color: colors.stone500 },
  error: { fontSize: 13, color: colors.rose500, textAlign: 'center' },
  empty: { alignItems: 'center', gap: 8, paddingVertical: 40 },
  emptyTitle: { fontSize: 16, fontWeight: '800', color: colors.stone700 },
  emptyText: { fontSize: 13, color: colors.stone500, textAlign: 'center' },
  card: { backgroundColor: colors.white, borderRadius: 18, padding: 16, gap: 4 },
  cardHead: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  name: { fontSize: 17, fontWeight: '800', color: colors.stone800 },
  badge: { backgroundColor: colors.amber500, borderRadius: 999, paddingHorizontal: 8, paddingVertical: 2 },
  badgeText: { fontSize: 11, fontWeight: '800', color: colors.white },
  detail: { fontSize: 13, color: colors.stone600 },
  sub: { fontSize: 12, color: colors.stone400 },
  cardActions: { flexDirection: 'row', gap: 8, marginTop: 8 },
  cardButton: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: colors.stone200,
  },
  cardButtonText: { fontSize: 13, fontWeight: '700', color: colors.stone600 },
  danger: { color: colors.rose500 },
  pressed: { opacity: 0.7 },
  disabled: { opacity: 0.5 },
});

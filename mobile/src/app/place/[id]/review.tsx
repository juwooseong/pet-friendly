import Ionicons from '@expo/vector-icons/Ionicons';
import { Image } from 'expo-image';
import { router, Stack, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api } from '@/api/client';
import { useSession } from '@/auth/useSession';
import { ErrorBox, PrimaryButton } from '@/components/form';
import { absoluteImageUrl, sizeLabel } from '@/places/format';
import { representativeOf, useMyPets } from '@/places/useRepresentativePet';
import { notifyReviewsChanged } from '@/reviews/reviewEvents';
import { pickReviewImage, uploadReviewImage } from '@/reviews/reviewImage';
import {
  createRequest,
  draftFromReview,
  draftProblem,
  emptyDraft,
  REVIEW_MAX_LENGTH,
  reviewVisitChips,
  updateRequest,
  VISIT_INDOOR_OPTIONS,
  type ReviewDraft,
} from '@/reviews/rules';
import { reviewErrorMessage, useMyReviews } from '@/reviews/useReviews';
import { colors } from '@/theme/colors';
import type { Pet } from '@/types/place';
import type { Review } from '@/types/review';

/**
 * 리뷰 쓰기·수정 (TSK-APP-006, 웹 상세의 리뷰 쓰기와 같은 내용): 별점, 내용(1000자), 사진 1장(줄여 올림),
 * 같이 다녀왔어요(내 반려동물·실내 함께). reviewId가 있으면 내 리뷰를 고친다.
 */
export default function ReviewFormScreen() {
  const { id, name, reviewId } = useLocalSearchParams<{ id: string; name?: string; reviewId?: string }>();
  const session = useSession();
  const loggedIn = !!session && !session.requiresPasswordChange;
  const mine = useMyReviews();
  const original = reviewId ? (mine.reviews.find((r) => r.id === reviewId) ?? null) : null;
  const title = reviewId ? '리뷰 수정' : '리뷰 쓰기';

  let body: React.ReactNode;
  if (!loggedIn) {
    body = (
      <View style={styles.center}>
        <Text style={styles.centerText}>리뷰는 로그인한 뒤 쓸 수 있어요.</Text>
        <PrimaryButton title="로그인" onPress={() => router.push('/login')} />
      </View>
    );
  } else if (reviewId && mine.loading) {
    body = (
      <View style={styles.center}>
        <ActivityIndicator color={colors.amber500} />
      </View>
    );
  } else if (reviewId && !original) {
    body = (
      <View style={styles.center}>
        <Text style={styles.centerText}>{mine.error || '고칠 리뷰를 찾지 못했어요. 이미 지워졌을 수 있어요.'}</Text>
        {mine.error ? <PrimaryButton title="다시 시도" onPress={mine.retry} /> : null}
      </View>
    );
  } else {
    // 수정할 리뷰가 바뀌면 입력을 새로 시작한다
    body = <ReviewForm key={original?.id ?? 'new'} placeId={id} placeName={name} original={original} />;
  }

  return (
    <>
      <Stack.Screen options={{ title }} />
      {body}
    </>
  );
}

function ReviewForm({ placeId, placeName, original }: { placeId: string; placeName?: string; original: Review | null }) {
  const insets = useSafeAreaInsets();
  const pets = useMyPets();
  const defaultPet = representativeOf(pets);
  const [draft, setDraft] = useState<ReviewDraft>(() => (original ? draftFromReview(original) : emptyDraft(null)));
  const [problem, setProblem] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const [picking, setPicking] = useState(false);
  const [photoError, setPhotoError] = useState('');

  // 대표 반려동물을 미리 골라 둔다 (반려동물 목록이 늦게 와도). 저장된 기록이 있으면 고르기 전까지 그대로 둔다
  const chosenPetId = draft.petId ?? (original?.visit ? null : (defaultPet?.id ?? null));
  const update = (patch: Partial<ReviewDraft>) => setDraft((d) => ({ ...d, petId: d.petId ?? chosenPetId, ...patch }));

  const pickPhoto = async () => {
    setPicking(true);
    setPhotoError('');
    try {
      const picked = await pickReviewImage();
      if (picked) update({ photo: { kind: 'new', ...picked } });
    } catch (err) {
      console.warn('[review] 사진 고르기 실패', err);
      setPhotoError(`사진을 고르지 못했어요. (${(err as Error)?.message ?? err})`);
    } finally {
      setPicking(false);
    }
  };

  const submit = async () => {
    const current = { ...draft, petId: chosenPetId };
    const issue = draftProblem(current);
    setProblem(issue);
    setError('');
    setPhotoError('');
    if (issue || saving) return;
    setSaving(true);
    let uploaded: string | undefined;
    if (current.photo.kind === 'new') {
      try {
        uploaded = (await uploadReviewImage(current.photo.uri)).imageUrl;
      } catch (err) {
        // 사진을 못 올렸으면 리뷰도 보내지 않는다 (사진 없이 저장되지 않게)
        console.warn('[review] 사진 올리기 실패', err);
        setPhotoError(reviewErrorMessage(err, `사진을 올리지 못했어요. (${(err as Error)?.message ?? err})`));
        setSaving(false);
        return;
      }
    }
    try {
      if (original) await api.put(`/reviews/${original.id}`, updateRequest(original, current, uploaded));
      else await api.post('/reviews', createRequest(placeId, current, uploaded));
      notifyReviewsChanged();
      router.back();
    } catch (err) {
      setError(reviewErrorMessage(err, original ? '리뷰를 고치지 못했어요.' : '리뷰를 올리지 못했어요.'));
      setSaving(false);
    }
  };

  const photoUri =
    draft.photo.kind === 'new'
      ? draft.photo.uri
      : draft.photo.kind === 'existing'
        ? absoluteImageUrl(draft.photo.thumbnailUrl ?? draft.photo.imageUrl)
        : null;
  const keepsOldVisit = !!original?.visit && draft.visitEnabled && !chosenPetId;

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView
        style={styles.screen}
        contentContainerStyle={[styles.content, { paddingBottom: insets.bottom + 32 }]}
        keyboardShouldPersistTaps="handled"
      >
        {placeName ? <Text style={styles.place}>{placeName}</Text> : null}
        {error ? <ErrorBox message={error} /> : null}

        <View style={styles.block}>
          <Text style={styles.label}>별점</Text>
          <View style={styles.stars}>
            {[1, 2, 3, 4, 5].map((n) => (
              <Pressable
                key={n}
                onPress={() => update({ rating: n })}
                accessibilityRole="button"
                accessibilityLabel={`별 ${n}개`}
                accessibilityState={{ selected: draft.rating === n }}
                hitSlop={4}
              >
                <Ionicons name={n <= draft.rating ? 'star' : 'star-outline'} size={36} color={colors.amber500} />
              </Pressable>
            ))}
          </View>
        </View>

        <View style={styles.block}>
          <Text style={styles.label}>리뷰</Text>
          <TextInput
            value={draft.content}
            onChangeText={(content) => update({ content })}
            maxLength={REVIEW_MAX_LENGTH}
            multiline
            textAlignVertical="top"
            placeholder="이 장소에 대한 리뷰를 남겨주세요."
            placeholderTextColor={colors.stone400}
            accessibilityLabel="리뷰 내용"
            style={styles.textarea}
          />
          <Text style={styles.counter}>
            {draft.content.length}/{REVIEW_MAX_LENGTH}
          </Text>
        </View>

        <View style={styles.block}>
          <Text style={styles.label}>사진 (선택, 1장)</Text>
          <View style={styles.photoRow}>
            {photoUri ? (
              <View>
                <Image source={{ uri: photoUri }} style={styles.photo} contentFit="cover" accessibilityLabel="첨부할 사진" />
                <Pressable
                  onPress={() => update({ photo: { kind: 'none' } })}
                  accessibilityRole="button"
                  accessibilityLabel="사진 빼기"
                  hitSlop={8}
                  style={styles.photoRemove}
                >
                  <Ionicons name="close" size={14} color={colors.white} />
                </Pressable>
              </View>
            ) : null}
            <Pressable
              onPress={pickPhoto}
              disabled={picking || saving}
              accessibilityRole="button"
              style={({ pressed }) => [styles.photoPick, pressed && styles.pressed]}
            >
              <Ionicons name="image-outline" size={18} color={colors.stone600} />
              <Text style={styles.photoPickText}>{photoUri ? '다른 사진' : '사진 고르기'}</Text>
            </Pressable>
          </View>
          {photoError ? (
            <Text style={styles.problem} accessibilityLiveRegion="polite">
              {photoError}
            </Text>
          ) : null}
          <Text style={styles.hint}>올릴 때 작게 줄이고, 찍은 위치 같은 정보는 지워요.</Text>
        </View>

        {pets && pets.length > 0 ? (
          <VisitField
            pets={pets}
            draft={draft}
            chosenPetId={chosenPetId}
            keepsOldVisit={keepsOldVisit}
            oldVisitText={reviewVisitChips(original?.visit).join(' · ')}
            onChange={update}
            defaultPetId={defaultPet?.id ?? null}
          />
        ) : null}

        {problem ? (
          <Text style={styles.problem} accessibilityLiveRegion="polite">
            {problem}
          </Text>
        ) : null}
        <PrimaryButton title={original ? '수정하기' : '리뷰 등록'} onPress={submit} loading={saving} />
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

/** 같이 다녀왔어요: 켜면 반려동물(지금 크기·체중으로 기록)과 실내 함께를 고른다 */
function VisitField({
  pets,
  draft,
  chosenPetId,
  keepsOldVisit,
  oldVisitText,
  onChange,
  defaultPetId,
}: {
  pets: Pet[];
  draft: ReviewDraft;
  chosenPetId: string | null;
  keepsOldVisit: boolean;
  oldVisitText: string;
  onChange: (patch: Partial<ReviewDraft>) => void;
  defaultPetId: string | null;
}) {
  return (
    <View style={styles.block} testID="visit-field">
      <View style={styles.switchRow}>
        <Text style={styles.label}>같이 다녀왔어요</Text>
        <Switch
          value={draft.visitEnabled}
          onValueChange={(visitEnabled) => onChange({ visitEnabled })}
          accessibilityLabel="같이 다녀왔어요"
          trackColor={{ true: colors.amber500, false: colors.stone200 }}
          thumbColor={colors.white}
        />
      </View>
      {draft.visitEnabled ? (
        <>
          {keepsOldVisit ? (
            <Text style={styles.hint}>지금 기록: {oldVisitText}. 반려동물을 고르면 지금 크기·체중으로 다시 기록해요.</Text>
          ) : null}
          <View style={styles.chips}>
            {pets.map((pet) => (
              <Choice
                key={pet.id}
                label={`${pet.name} · ${sizeLabel(pet.sizeCategory)}`}
                selected={chosenPetId === pet.id}
                onPress={() => onChange({ petId: pet.id })}
              />
            ))}
          </View>
          <View style={styles.chips}>
            {VISIT_INDOOR_OPTIONS.map((option) => (
              <Choice
                key={option.value}
                label={option.label}
                selected={draft.indoor === option.value}
                // 저장된 기록을 고칠 때는 반려동물이 있어야 다시 기록할 수 있다
                onPress={() => onChange({ indoor: option.value, petId: chosenPetId ?? defaultPetId })}
              />
            ))}
          </View>
          <Text style={styles.hint}>다녀온 기록은 다른 분들께 ‘소형 1이 다녀갔어요’처럼 보여요. 공식 동반 조건은 아니에요.</Text>
        </>
      ) : null}
    </View>
  );
}

function Choice({ label, selected, onPress }: { label: string; selected: boolean; onPress: () => void }) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="radio"
      accessibilityState={{ selected }}
      style={[styles.choice, selected && styles.choiceOn]}
    >
      <Text style={[styles.choiceText, selected && styles.choiceTextOn]}>{label}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  screen: { flex: 1, backgroundColor: colors.cream50 },
  content: { padding: 16, gap: 18 },
  center: { flex: 1, alignItems: 'stretch', justifyContent: 'center', gap: 14, padding: 24, backgroundColor: colors.cream50 },
  centerText: { fontSize: 14, color: colors.stone600, textAlign: 'center' },
  place: { fontSize: 18, fontWeight: '800', color: colors.stone800 },
  block: { gap: 8 },
  label: { fontSize: 14, fontWeight: '800', color: colors.stone700 },
  stars: { flexDirection: 'row', gap: 6 },
  textarea: {
    minHeight: 140,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: colors.stone200,
    backgroundColor: colors.white,
    padding: 12,
    fontSize: 15,
    lineHeight: 22,
    color: colors.stone800,
  },
  counter: { alignSelf: 'flex-end', fontSize: 12, color: colors.stone400 },
  photoRow: { flexDirection: 'row', alignItems: 'center', gap: 12 },
  photo: { width: 72, height: 72, borderRadius: 14, backgroundColor: colors.stone100 },
  photoRemove: {
    position: 'absolute',
    top: -6,
    right: -6,
    width: 22,
    height: 22,
    borderRadius: 11,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.stone700,
  },
  photoPick: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 14,
    minHeight: 44,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: colors.stone200,
    backgroundColor: colors.white,
  },
  photoPickText: { fontSize: 14, fontWeight: '700', color: colors.stone600 },
  pressed: { opacity: 0.75 },
  hint: { fontSize: 12, lineHeight: 18, color: colors.stone500 },
  switchRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  choice: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.stone200,
    backgroundColor: colors.white,
  },
  choiceOn: { backgroundColor: colors.amber500, borderColor: colors.amber500 },
  choiceText: { fontSize: 13, fontWeight: '700', color: colors.stone600 },
  choiceTextOn: { color: colors.white },
  problem: { fontSize: 13, color: colors.rose500 },
});

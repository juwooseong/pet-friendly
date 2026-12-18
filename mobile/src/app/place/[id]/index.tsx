import Ionicons from '@expo/vector-icons/Ionicons';
import { router, Stack, useLocalSearchParams } from 'expo-router';
import * as WebBrowser from 'expo-web-browser';
import { useState } from 'react';
import {
  ActivityIndicator,
  Linking,
  Pressable,
  RefreshControl,
  ScrollView,
  Share,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Character, StateMessage } from '@/components/Character';
import { PhotoGallery } from '@/components/PhotoGallery';
import { PlaceCard } from '@/components/PlaceCard';
import { ReviewItem } from '@/components/ReviewItem';
import {
  extraInfoItems,
  galleryOf,
  hasPetPolicyInfo,
  homepageUrl,
  isSalon,
  isServiceCategory,
  kakaoDirectionsUrl,
  parseServiceHours,
  petAmenities,
  petRequirementBadges,
  policyTip,
  shareMessage,
  sourceText,
  telUrl,
  visitDetailParts,
  visitSizeText,
} from '@/places/detail';
import { formatRating, isOpen24Hours, sizeLabel } from '@/places/format';
import { STALE_HINT, STALE_LABEL, lastCheckedLine } from '@/places/freshness';
import {
  NEARBY_HOSPITAL_RADIUS_KM,
  useFavorite,
  useNearbyHospitals,
  usePlaceConfirmation,
  usePlaceDetail,
} from '@/places/usePlaceDetail';
import { findMyReview } from '@/reviews/rules';
import { useDeleteReview, usePlaceReviews } from '@/reviews/useReviews';
import { useSession } from '@/auth/useSession';
import { colors } from '@/theme/colors';
import type { PlaceDetail } from '@/types/place';

type IconName = React.ComponentProps<typeof Ionicons>['name'];

function Section({ icon, title, children, testID }: { icon: IconName; title: string; children: React.ReactNode; testID?: string }) {
  return (
    <View style={styles.section} testID={testID}>
      <View style={styles.sectionHeader}>
        <Ionicons name={icon} size={18} color={colors.amber500} />
        <Text style={styles.sectionTitle} accessibilityRole="header">
          {title}
        </Text>
      </View>
      {children}
    </View>
  );
}

function Pill({ label, tone = 'mint' }: { label: string; tone?: 'mint' | 'amber' }) {
  return (
    <View style={[styles.pill, tone === 'amber' ? styles.pillAmber : styles.pillMint]}>
      <Text style={[styles.pillText, tone === 'amber' ? styles.pillTextAmber : styles.pillTextMint]}>{label}</Text>
    </View>
  );
}

function Tip({ text }: { text: string }) {
  return (
    <View style={styles.tip}>
      <Ionicons name="search" size={14} color={colors.mint700} />
      <Text style={styles.tipText}>{text}</Text>
    </View>
  );
}

function ActionButton({
  icon,
  label,
  onPress,
  tone = 'plain',
  accessibilityLabel,
  disabled,
  testID,
}: {
  icon: IconName;
  label: string;
  onPress: () => void;
  tone?: 'plain' | 'primary' | 'favorite';
  accessibilityLabel?: string;
  disabled?: boolean;
  testID?: string;
}) {
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled}
      accessibilityRole="button"
      accessibilityLabel={accessibilityLabel ?? label}
      testID={testID}
      style={({ pressed }) => [
        styles.action,
        tone === 'primary' && styles.actionPrimary,
        tone === 'favorite' && styles.actionFavorite,
        pressed && styles.actionPressed,
      ]}
    >
      <Ionicons
        name={icon}
        size={18}
        color={tone === 'primary' ? colors.white : tone === 'favorite' ? colors.rose500 : colors.stone600}
      />
      <Text
        style={[
          styles.actionText,
          tone === 'primary' && styles.actionTextPrimary,
          tone === 'favorite' && styles.actionTextFavorite,
        ]}
        numberOfLines={1}
      >
        {label}
      </Text>
    </Pressable>
  );
}

const openUrl = (url: string) => {
  void Linking.openURL(url).catch(() => {});
};

/**
 * 장소 상세 (TSK-APP-004, 웹 PlaceDetailPage와 같은 내용·순서):
 * 사진 → 이름·평점·공유·즐겨찾기 → 동반 수칙(방문자 기록) 또는 병원·미용 영업 정보 → 소개·운영 시간·편의시설·부가 정보
 * → 전화·카카오맵 길찾기 → 마지막 확인일·"아직 그대로인가요?"(TSK-APP-009) → 근처 동물병원 → 리뷰(TSK-APP-006).
 */
export default function PlaceDetailScreen() {
  const { id, name } = useLocalSearchParams<{ id: string; name?: string }>();
  const { state, loading, refreshing, refresh, retry } = usePlaceDetail(id);
  const place = state?.status === 'ok' ? state.place : null;

  return (
    <>
      <Stack.Screen options={{ title: place?.name ?? name ?? '장소' }} />
      {loading ? (
        <View style={styles.center}>
          <ActivityIndicator color={colors.amber500} />
        </View>
      ) : state?.status === 'not-found' ? (
        <View style={styles.center}>
          <StateMessage pose="kongi-lost" title="장소 정보를 찾을 수 없어요" text="삭제되었거나 잘못된 주소일 수 있어요." />
        </View>
      ) : state?.status === 'error' ? (
        <View style={styles.center}>
          <StateMessage pose="kongi-lost" title={state.message} tone="error">
            <Pressable onPress={retry} accessibilityRole="button" style={styles.retry}>
              <Text style={styles.retryText}>다시 시도</Text>
            </Pressable>
          </StateMessage>
        </View>
      ) : place ? (
        <PlaceDetailContent place={place} refreshing={refreshing} onRefresh={refresh} />
      ) : null}
    </>
  );
}

function PlaceDetailContent({
  place,
  refreshing,
  onRefresh,
}: {
  place: PlaceDetail;
  refreshing: boolean;
  onRefresh: () => void;
}) {
  const insets = useSafeAreaInsets();
  const favorite = useFavorite(place.id);
  const confirmation = usePlaceConfirmation(place);
  const { freshness } = confirmation;
  const hospitals = useNearbyHospitals(place);
  const images = galleryOf(place);
  const [imageIndex, setImageIndex] = useState(0);
  const source = sourceText(place, images[imageIndex] ?? null);

  const service = isServiceCategory(place.category);
  const salon = isSalon(place);
  const hoursWord = salon ? '영업 시간' : '진료 시간';
  const phone = place.phone?.trim() || null;
  const tel = telUrl(phone);
  const directions = kakaoDirectionsUrl(place);
  const homepage = homepageUrl(place);
  const badges = petRequirementBadges(place);
  const amenities = petAmenities(place);
  const extras = extraInfoItems(place);
  const visit = place.visitSummary?.count ? place.visitSummary : null;
  const policy = place.petPolicyDetail ?? {};

  const share = () => {
    void Share.share({ message: shareMessage(place), title: place.name }).catch(() => {});
  };

  return (
    <ScrollView
      style={styles.screen}
      contentContainerStyle={{ paddingBottom: insets.bottom + 32 }}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} colors={[colors.amber500]} />}
    >
      <PhotoGallery images={images} name={place.name} caption={source} onIndexChange={setImageIndex} />
      {source ? <Text style={styles.source}>{source}</Text> : null}

      <View style={styles.body}>
        <View style={styles.titleBlock}>
          {place.categoryName ? <Text style={styles.category}>{place.categoryName}</Text> : null}
          <Text style={styles.name} accessibilityRole="header">
            {place.name}
          </Text>
          {place.address ? <Text style={styles.address}>{place.address}</Text> : null}
          <View style={styles.ratingRow}>
            <Ionicons name="star" size={15} color={colors.amber500} />
            <Text style={styles.rating}>{formatRating(place.rating, place.reviewCount)}</Text>
            <Text style={styles.reviewCount}>리뷰 {place.reviewCount ?? 0}개</Text>
          </View>
        </View>

        <View style={styles.actions}>
          <ActionButton
            icon={favorite.favorited ? 'heart' : 'heart-outline'}
            label={favorite.favorited ? '즐겨찾기됨' : '즐겨찾기'}
            tone={favorite.favorited ? 'favorite' : 'plain'}
            onPress={favorite.toggle}
            disabled={favorite.busy}
            accessibilityLabel={favorite.favorited ? '즐겨찾기 해제' : '즐겨찾기에 담기'}
            testID="favorite-button"
          />
          <ActionButton icon="share-social-outline" label="공유" onPress={share} accessibilityLabel="공유하기" />
          {directions ? (
            <ActionButton icon="navigate-outline" label="길찾기" onPress={() => openUrl(directions)} accessibilityLabel="카카오맵 길찾기" />
          ) : null}
        </View>
        {favorite.error ? <Text style={styles.inlineError}>{favorite.error}</Text> : null}
        {freshness.stale ? (
          <View style={styles.staleNotice} accessibilityRole="alert" testID="stale-notice">
            <Ionicons name="warning-outline" size={16} color={colors.amber700} />
            <Text style={styles.staleNoticeText}>
              <Text style={styles.bold}>{STALE_LABEL}</Text> · {STALE_HINT}
            </Text>
          </View>
        ) : null}

        {service ? (
          <Section icon={salon ? 'cut-outline' : 'medkit-outline'} title={salon ? '영업 정보' : '진료 정보'} testID="service-info">
            {isOpen24Hours(place.operatingHours) ? <Pill label="24시" tone="amber" /> : null}
            {parseServiceHours(place.operatingHours).length > 0 ? (
              <View style={styles.rows}>
                {parseServiceHours(place.operatingHours).map((item, i) => (
                  <View key={i} style={styles.row}>
                    {item.label ? <Text style={styles.rowLabel}>{item.label}</Text> : null}
                    <Text style={styles.rowValue}>{item.value}</Text>
                  </View>
                ))}
              </View>
            ) : (
              <Text style={styles.muted}>등록된 {hoursWord} 정보가 없어요.</Text>
            )}
            {tel ? (
              <ActionButton icon="call" label={`전화하기 ${phone}`} tone="primary" onPress={() => openUrl(tel)} />
            ) : null}
            <Tip text={`${hoursWord}은 바뀔 수 있어요. ${tel ? '가기 전에 전화로 확인부터 해요.' : '가기 전에 꼭 확인해요.'}`} />
          </Section>
        ) : (
          <Section icon="paw-outline" title="반려동물 동반 수칙" testID="pet-policy">
            {hasPetPolicyInfo(place) ? (
              <>
                {place.allowedSizes && place.allowedSizes.length > 0 ? (
                  <View style={styles.pills}>
                    {place.allowedSizes.map((size) => (
                      <Pill key={size} label={sizeLabel(size)} />
                    ))}
                  </View>
                ) : null}
                {place.maxWeightLimitKg != null ? (
                  <Text style={styles.text}>최대 체중 {place.maxWeightLimitKg}kg까지 동반 가능</Text>
                ) : null}
                {badges.length > 0 ? (
                  <View style={styles.pills}>
                    {badges.map((badge) => (
                      <Pill key={badge} label={badge} />
                    ))}
                  </View>
                ) : null}
                {policy.allowedPetsText ? <Text style={styles.text}>{policy.allowedPetsText}</Text> : null}
                {policy.etcText ? <Text style={styles.muted}>{policy.etcText}</Text> : null}
              </>
            ) : (
              <Text style={styles.muted}>등록된 반려동물 동반 수칙 정보가 없어요.</Text>
            )}
            <Tip text={policyTip(place)} />
            {visit ? (
              <View style={styles.visit} testID="visit-summary">
                <Text style={styles.visitTitle}>방문자 기록 {visit.count}건</Text>
                {visitSizeText(visit) ? <Text style={styles.visitText}>{visitSizeText(visit)}</Text> : null}
                {visitDetailParts(visit).length > 0 ? (
                  <Text style={styles.visitText}>{visitDetailParts(visit).join(' · ')}</Text>
                ) : null}
                <Text style={styles.visitNote}>다녀온 분들이 남긴 기록이에요. 공식 동반 조건은 아니에요.</Text>
              </View>
            ) : null}
          </Section>
        )}

        {place.description ? (
          <Section icon="information-circle-outline" title="장소 소개">
            <Text style={styles.text}>{place.description}</Text>
          </Section>
        ) : null}

        {place.operatingHours && !service ? (
          <Section icon="time-outline" title="운영 시간">
            <Text style={styles.text}>{place.operatingHours}</Text>
          </Section>
        ) : null}

        {amenities.length > 0 ? (
          <Section icon="gift-outline" title="반려견 편의시설">
            <View style={styles.rows}>
              {amenities.map((item) => (
                <View key={item.label} style={styles.row}>
                  <Text style={styles.rowLabel}>{item.label}</Text>
                  <Text style={styles.rowValue}>{item.value}</Text>
                </View>
              ))}
            </View>
          </Section>
        ) : null}

        {extras.length > 0 || homepage || (phone && !service) ? (
          <Section icon="list-outline" title="이용 정보">
            <View style={styles.rows}>
              {extras.map((item) => (
                <View key={item.label} style={styles.row}>
                  <Text style={styles.rowLabel}>{item.label}</Text>
                  <Text style={styles.rowValue}>{item.value}</Text>
                </View>
              ))}
              {phone && !service ? (
                <Pressable
                  onPress={tel ? () => openUrl(tel) : undefined}
                  disabled={!tel}
                  accessibilityRole={tel ? 'link' : 'text'}
                  accessibilityLabel={tel ? `전화 걸기 ${phone}` : `전화 ${phone}`}
                  style={styles.row}
                >
                  <Text style={styles.rowLabel}>전화</Text>
                  <Text style={[styles.rowValue, tel && styles.link]}>{phone}</Text>
                </Pressable>
              ) : null}
              {homepage ? (
                <Pressable
                  onPress={() => void WebBrowser.openBrowserAsync(homepage)}
                  accessibilityRole="link"
                  style={styles.row}
                >
                  <Text style={styles.rowLabel}>홈페이지</Text>
                  <Text style={[styles.rowValue, styles.link]} numberOfLines={1}>
                    {homepage}
                  </Text>
                </Pressable>
              ) : null}
            </View>
          </Section>
        ) : null}

        <View style={styles.freshness} testID="freshness">
          <View style={styles.lastCheckedRow}>
            <Ionicons name="calendar-outline" size={14} color={colors.mint700} />
            <Text style={styles.lastChecked} testID="last-checked">
              {lastCheckedLine(freshness)}
            </Text>
            {freshness.stale ? <Pill label={STALE_LABEL} tone="amber" /> : null}
          </View>
          {confirmation.result ? (
            <Text style={styles.confirmResult} accessibilityLiveRegion="polite" testID="confirm-result">
              {confirmation.result === 'done'
                ? '확인해 주셔서 고마워요! 다른 분들께 큰 도움이 돼요.'
                : '오늘 이미 확인해 주셨어요. 고마워요!'}
            </Text>
          ) : (
            <View style={styles.confirmRow}>
              <Text style={styles.confirmQuestion}>아직 그대로인가요?</Text>
              <Pressable
                onPress={confirmation.confirm}
                disabled={confirmation.busy}
                accessibilityRole="button"
                accessibilityLabel="정보가 아직 그대로예요"
                style={({ pressed }) => [styles.confirmButton, styles.confirmSame, (pressed || confirmation.busy) && styles.pressedDim]}
                testID="confirm-same"
              >
                <Text style={styles.confirmSameText}>그대로예요</Text>
              </Pressable>
              <Pressable
                onPress={() =>
                  favorite.loggedIn
                    ? router.push({ pathname: '/place/[id]/report', params: { id: place.id } })
                    : router.push('/login')
                }
                accessibilityRole="button"
                accessibilityLabel="정보가 달라졌어요, 제보하기"
                style={({ pressed }) => [styles.confirmButton, styles.confirmChanged, pressed && styles.pressedDim]}
                testID="confirm-changed"
              >
                <Text style={styles.confirmChangedText}>달라졌어요</Text>
              </Pressable>
            </View>
          )}
          {confirmation.error ? <Text style={styles.inlineError}>{confirmation.error}</Text> : null}
        </View>

        {hospitals.length > 0 ? (
          <Section icon="medkit-outline" title="근처 동물병원" testID="nearby-hospitals">
            <Text style={styles.muted}>{NEARBY_HOSPITAL_RADIUS_KM}km 안에서 가까운 곳</Text>
            <View style={styles.hospitals}>
              {hospitals.map((hospital) => (
                <PlaceCard key={hospital.id} place={hospital} />
              ))}
            </View>
          </Section>
        ) : null}

        <PlaceReviews placeId={place.id} placeName={place.name} />
      </View>
    </ScrollView>
  );
}

/** 리뷰: 쓰기(한 장소에 하나 — 썼으면 수정), 목록, 내 리뷰는 수정·삭제 */
function PlaceReviews({ placeId, placeName }: { placeId: string; placeName: string }) {
  const session = useSession();
  const userId = session && !session.requiresPasswordChange ? session.user.id : null;
  const { reviews, error, loading, retry } = usePlaceReviews(placeId);
  const remove = useDeleteReview();
  const mine = findMyReview(reviews, userId);

  const write = () => {
    if (!userId) {
      router.push('/login');
      return;
    }
    router.push({
      pathname: '/place/[id]/review',
      params: mine ? { id: placeId, name: placeName, reviewId: mine.id } : { id: placeId, name: placeName },
    });
  };

  return (
    <Section icon="chatbubble-ellipses-outline" title={`리뷰 ${reviews.length > 0 ? reviews.length : ''}`.trim()} testID="reviews">
      {loading ? null : (
        <ActionButton
          icon={mine ? 'create-outline' : 'pencil'}
          label={!userId ? '로그인하고 리뷰 쓰기' : mine ? '내 리뷰 수정' : '리뷰 쓰기'}
          tone={mine ? 'plain' : 'primary'}
          onPress={write}
          testID="write-review"
        />
      )}
      {!mine && !loading ? (
        <Text style={styles.muted}>크기 제한, 실내 출입 같은 동반 조건도 함께 적어 주시면 다음 친구들에게 큰 도움이 돼요.</Text>
      ) : null}
      {remove.error ? <Text style={styles.inlineError}>{remove.error}</Text> : null}
      {loading ? (
        <ActivityIndicator color={colors.amber500} />
      ) : error ? (
        <View style={styles.reviewError}>
          <Text style={styles.inlineError}>{error}</Text>
          <Pressable onPress={retry} accessibilityRole="button" hitSlop={8}>
            <Text style={styles.reportLink}>다시 시도</Text>
          </Pressable>
        </View>
      ) : reviews.length === 0 ? (
        <View style={styles.noReviews}>
          <Character pose="nabi-review" height={64} />
          <Text style={[styles.muted, styles.flex1]}>아직 리뷰가 없어요. 첫 리뷰를 남겨 주세요!</Text>
        </View>
      ) : (
        <View>
          {reviews.map((review) => (
            <ReviewItem
              key={review.id}
              review={review}
              title={review.userNickname}
              busy={remove.deletingId === review.id}
              onEdit={review.id === mine?.id ? write : undefined}
              onDelete={review.id === mine?.id ? () => remove.confirmDelete(review) : undefined}
            />
          ))}
        </View>
      )}
    </Section>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.cream50 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24, backgroundColor: colors.cream50 },
  retry: { paddingHorizontal: 18, paddingVertical: 10, borderRadius: 12, backgroundColor: colors.amber500 },
  retryText: { color: colors.white, fontWeight: '700' },
  source: { fontSize: 11, color: colors.stone400, paddingHorizontal: 16, paddingTop: 6 },
  body: { padding: 16, gap: 14 },
  titleBlock: { gap: 4 },
  category: { fontSize: 12, fontWeight: '700', color: colors.amber700 },
  name: { fontSize: 24, lineHeight: 31, fontWeight: '800', color: colors.stone800 },
  address: { fontSize: 13, color: colors.stone500 },
  ratingRow: { flexDirection: 'row', alignItems: 'center', gap: 4, marginTop: 4 },
  rating: { fontSize: 15, fontWeight: '800', color: colors.amber600 },
  reviewCount: { fontSize: 13, color: colors.stone500, marginLeft: 4 },
  actions: { flexDirection: 'row', gap: 8 },
  action: {
    flex: 1,
    minHeight: 46,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingHorizontal: 10,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: colors.stone200,
    backgroundColor: colors.white,
  },
  actionPrimary: { backgroundColor: colors.amber500, borderColor: colors.amber500, flex: 0 },
  actionFavorite: { backgroundColor: '#fff1f2', borderColor: '#fecdd3' },
  actionPressed: { opacity: 0.75 },
  actionText: { fontSize: 14, fontWeight: '700', color: colors.stone600 },
  actionTextPrimary: { color: colors.white },
  actionTextFavorite: { color: colors.rose500 },
  inlineError: { fontSize: 12, color: colors.rose500 },
  section: { backgroundColor: colors.white, borderRadius: 20, padding: 16, gap: 10 },
  sectionHeader: { flexDirection: 'row', alignItems: 'center', gap: 6 },
  sectionTitle: { fontSize: 16, fontWeight: '800', color: colors.stone800 },
  pills: { flexDirection: 'row', flexWrap: 'wrap', gap: 6 },
  pill: { alignSelf: 'flex-start', borderRadius: 999, borderWidth: 1, paddingHorizontal: 10, paddingVertical: 4 },
  pillMint: { backgroundColor: colors.mint50, borderColor: '#bfe9d6' },
  pillAmber: { backgroundColor: '#fff1f2', borderColor: '#fecdd3' },
  pillText: { fontSize: 12, fontWeight: '700' },
  pillTextMint: { color: colors.mint700 },
  pillTextAmber: { color: '#e11d48' },
  text: { fontSize: 14, lineHeight: 21, color: colors.stone700 },
  muted: { fontSize: 13, lineHeight: 19, color: colors.stone500 },
  tip: {
    flexDirection: 'row',
    gap: 6,
    alignItems: 'flex-start',
    backgroundColor: colors.mint50,
    borderRadius: 12,
    padding: 10,
  },
  tipText: { flex: 1, fontSize: 12, lineHeight: 18, color: colors.mint700 },
  visit: {
    gap: 3,
    padding: 12,
    borderRadius: 14,
    borderWidth: 1,
    borderStyle: 'dashed',
    borderColor: '#fcd34d',
    backgroundColor: colors.amber50,
  },
  visitTitle: { fontSize: 13, fontWeight: '800', color: colors.amber700 },
  visitText: { fontSize: 13, color: colors.stone700 },
  visitNote: { fontSize: 11, color: colors.stone500, marginTop: 2 },
  rows: { gap: 8 },
  row: { flexDirection: 'row', gap: 12 },
  rowLabel: { width: 68, fontSize: 13, fontWeight: '700', color: colors.stone500 },
  rowValue: { flex: 1, fontSize: 13, lineHeight: 19, color: colors.stone700 },
  link: { color: colors.amber600, textDecorationLine: 'underline' },
  staleNotice: {
    flexDirection: 'row',
    gap: 8,
    alignItems: 'flex-start',
    padding: 12,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: '#fde68a',
    backgroundColor: colors.amber50,
  },
  staleNoticeText: { flex: 1, fontSize: 13, lineHeight: 19, color: colors.amber700 },
  bold: { fontWeight: '800' },
  freshness: { gap: 8, paddingTop: 12, borderTopWidth: 1, borderTopColor: colors.stone100 },
  lastCheckedRow: { flexDirection: 'row', alignItems: 'center', gap: 6, flexWrap: 'wrap' },
  lastChecked: { fontSize: 12, color: colors.stone500 },
  confirmRow: { flexDirection: 'row', alignItems: 'center', gap: 8, flexWrap: 'wrap' },
  confirmQuestion: { fontSize: 14, fontWeight: '800', color: colors.stone700 },
  confirmButton: { borderRadius: 12, borderWidth: 1, paddingHorizontal: 14, paddingVertical: 10 },
  confirmSame: { backgroundColor: colors.mint50, borderColor: '#bfe9d6' },
  confirmSameText: { fontSize: 14, fontWeight: '800', color: colors.mint700 },
  confirmChanged: { backgroundColor: colors.stone100, borderColor: colors.stone200 },
  confirmChangedText: { fontSize: 14, fontWeight: '800', color: colors.stone600 },
  confirmResult: { fontSize: 14, fontWeight: '700', color: colors.mint700 },
  pressedDim: { opacity: 0.6 },
  reportLink: { fontSize: 13, fontWeight: '800', color: colors.amber600, paddingVertical: 6 },
  hospitals: { gap: 10 },
  reviewError: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  noReviews: { flexDirection: 'row', alignItems: 'center', gap: 12 },
  flex1: { flex: 1 },
});

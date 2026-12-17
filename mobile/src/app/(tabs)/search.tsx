import Ionicons from '@expo/vector-icons/Ionicons';
import { useLocalSearchParams } from 'expo-router';
import { useCallback, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from 'react-native';
import { PlaceCard } from '@/components/PlaceCard';
import {
  CATEGORIES,
  DATA_SOURCE_NOTICE,
  isPlaceCategory,
  isServiceCategory,
  SIZES,
  sizeLabel,
} from '@/places/format';
import { fallbackMessage, getCurrentCoords, type LocationResult } from '@/places/location';
import { usePlaceSearch } from '@/places/usePlaceSearch';
import { useRepresentativePet } from '@/places/useRepresentativePet';
import { colors } from '@/theme/colors';
import type { PlaceCategory, PlaceSummary, SizeCategory } from '@/types/place';

const RADII = [1, 3, 5, 10];

function Chip({
  label,
  selected,
  onPress,
  icon,
}: {
  label: string;
  selected: boolean;
  onPress: () => void;
  icon?: React.ComponentProps<typeof Ionicons>['name'];
}) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityState={{ selected }}
      accessibilityLabel={label}
      style={[styles.chip, selected && styles.chipSelected]}
    >
      {icon ? <Ionicons name={icon} size={14} color={selected ? colors.white : colors.stone600} /> : null}
      <Text style={[styles.chipText, selected && styles.chipTextSelected]}>{label}</Text>
    </Pressable>
  );
}

/**
 * 탐색 (TSK-APP-003): 키워드·유형·반려동물 크기, "확인된 곳만 보기", 내 위치 근처(반경), 무한 스크롤.
 * 홈 바로가기는 ?category=CAFE&t=… 로 들어온다 (t: 같은 바로가기를 다시 눌러도 적용되게).
 */
export default function SearchScreen() {
  const params = useLocalSearchParams<{ category?: string; t?: string }>();

  const [draftKeyword, setDraftKeyword] = useState('');
  const [keyword, setKeyword] = useState('');
  const [category, setCategory] = useState<PlaceCategory | null>(
    isPlaceCategory(params.category) ? params.category : null
  );
  /** undefined = 아직 고르지 않음 → 대표 반려동물 크기를 쓴다 */
  const [sizeChoice, setSizeChoice] = useState<SizeCategory | null | undefined>(undefined);
  const [sizeVerifiedOnly, setSizeVerifiedOnly] = useState(false);
  const [location, setLocation] = useState<LocationResult | null>(null);
  const [locating, setLocating] = useState(false);
  const [radiusKm, setRadiusKm] = useState(3);

  // 홈 바로가기로 다시 들어오면 그 유형으로 (렌더 중 조정: 매개변수가 바뀐 때만)
  const paramKey = `${params.category ?? ''}|${params.t ?? ''}`;
  const [appliedParamKey, setAppliedParamKey] = useState(paramKey);
  if (paramKey !== appliedParamKey) {
    setAppliedParamKey(paramKey);
    setCategory(isPlaceCategory(params.category) ? params.category : null);
  }

  const pet = useRepresentativePet();
  const sizeCategory = sizeChoice === undefined ? (pet?.sizeCategory ?? null) : sizeChoice;
  const serviceSelected = isServiceCategory(category);

  const search = usePlaceSearch(
    {
      keyword,
      category,
      sizeCategory,
      sizeVerifiedOnly,
      coords: location?.coords ?? null,
      radiusKm,
    },
    !locating
  );

  const toggleNearby = async () => {
    if (location) {
      setLocation(null);
      return;
    }
    setLocating(true);
    setLocation(await getCurrentCoords());
    setLocating(false);
  };

  const submitKeyword = () => setKeyword(draftKeyword);
  const clearKeyword = () => {
    setDraftKeyword('');
    setKeyword('');
  };

  const renderItem = useCallback(
    ({ item }: { item: PlaceSummary }) => <PlaceCard place={item} sizeCategory={serviceSelected ? null : sizeCategory} />,
    [sizeCategory, serviceSelected]
  );

  const locationNotice = fallbackMessage(location?.fallbackReason ?? null);

  const header = (
    <View style={styles.listHeader}>
      {serviceSelected ? (
        <Text style={styles.info}>동물병원·미용은 반려동물 크기와 상관없이 모두 보여 드려요. 가기 전에 전화로 확인해 주세요.</Text>
      ) : null}
      {!serviceSelected && sizeCategory ? (
        <View style={styles.verifiedRow}>
          <View style={styles.verifiedText}>
            <Text style={styles.verifiedLabel}>{sizeLabel(sizeCategory)} 동반이 확인된 곳만 보기</Text>
            <Text style={styles.info}>
              {sizeVerifiedOnly
                ? '크기 정보가 없는 곳은 빼고 보여 드려요.'
                : "확인된 곳을 먼저, 크기 정보가 없는 곳은 '크기 조건 확인 필요'로 보여 드려요."}
            </Text>
          </View>
          <Switch
            value={sizeVerifiedOnly}
            onValueChange={setSizeVerifiedOnly}
            trackColor={{ true: colors.amber500, false: colors.stone200 }}
            thumbColor={colors.white}
            accessibilityLabel={`${sizeLabel(sizeCategory)} 동반이 확인된 곳만 보기`}
          />
        </View>
      ) : null}
      {!serviceSelected && pet && sizeChoice === undefined ? (
        <Text style={styles.info}>
          대표 반려동물 <Text style={styles.petName}>{pet.name}</Text>({sizeLabel(pet.sizeCategory)}) 크기로 골랐어요.
        </Text>
      ) : null}
      {locationNotice ? <Text style={styles.warning}>{locationNotice}</Text> : null}
      {!search.loading && !search.error && search.total > 0 ? (
        <Text style={styles.count}>
          {location ? `반경 ${radiusKm}km 안 ` : ''}
          {search.total.toLocaleString('ko-KR')}곳{location ? ' · 가까운 순' : ''}
        </Text>
      ) : null}
    </View>
  );

  let empty: React.ReactNode = null;
  if (search.loading || locating) {
    empty = (
      <View style={styles.state}>
        <ActivityIndicator color={colors.amber500} />
        <Text style={styles.stateText}>{locating ? '내 위치를 찾는 중이에요…' : '장소를 찾는 중이에요…'}</Text>
      </View>
    );
  } else if (search.error) {
    empty = (
      <View style={styles.state}>
        <Text style={styles.errorText}>{search.error}</Text>
        <Pressable onPress={search.retry} accessibilityRole="button" style={styles.retry}>
          <Text style={styles.retryText}>다시 시도</Text>
        </Pressable>
      </View>
    );
  } else {
    empty = (
      <View style={styles.state}>
        <Text style={styles.stateTitle}>검색 결과가 없어요</Text>
        <Text style={styles.stateText}>
          {location ? '반경을 넓히거나 ' : ''}키워드나 조건을 바꿔 다시 찾아보세요.
        </Text>
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <View style={styles.filters}>
        <View style={styles.searchBox}>
          <Ionicons name="search" size={18} color={colors.stone400} />
          <TextInput
            value={draftKeyword}
            onChangeText={setDraftKeyword}
            onSubmitEditing={submitKeyword}
            placeholder="장소 이름이나 주소"
            placeholderTextColor={colors.stone400}
            returnKeyType="search"
            accessibilityLabel="장소 이름이나 주소로 검색"
            style={styles.searchInput}
          />
          {draftKeyword ? (
            <Pressable onPress={clearKeyword} accessibilityRole="button" accessibilityLabel="검색어 지우기" hitSlop={10}>
              <Ionicons name="close-circle" size={18} color={colors.stone400} />
            </Pressable>
          ) : null}
        </View>

        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.chips}>
          <Chip label="전체" selected={category === null} onPress={() => setCategory(null)} />
          {CATEGORIES.map((c) => (
            <Chip
              key={c.value}
              label={c.shortLabel}
              selected={category === c.value}
              onPress={() => setCategory(category === c.value ? null : c.value)}
            />
          ))}
        </ScrollView>

        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.chips}>
          <Chip
            label={locating ? '위치 찾는 중' : '내 근처'}
            icon="navigate"
            selected={!!location}
            onPress={toggleNearby}
          />
          {location
            ? RADII.map((r) => (
                <Chip key={r} label={`${r}km`} selected={radiusKm === r} onPress={() => setRadiusKm(r)} />
              ))
            : null}
          {!serviceSelected ? (
            <>
              <View style={styles.divider} />
              {SIZES.map((s) => (
                <Chip
                  key={s.value}
                  label={s.label}
                  selected={sizeCategory === s.value}
                  onPress={() => setSizeChoice(sizeCategory === s.value ? null : s.value)}
                />
              ))}
            </>
          ) : null}
        </ScrollView>
      </View>

      <FlatList
        data={search.places}
        keyExtractor={(item) => item.id}
        renderItem={renderItem}
        ListHeaderComponent={header}
        ListEmptyComponent={empty}
        ListFooterComponent={
          search.places.length > 0 ? (
            search.loadingMore ? (
              <ActivityIndicator color={colors.amber500} style={styles.footer} />
            ) : !search.hasNext ? (
              <Text style={[styles.footer, styles.source]}>{DATA_SOURCE_NOTICE}</Text>
            ) : undefined
          ) : undefined
        }
        contentContainerStyle={styles.list}
        ItemSeparatorComponent={Separator}
        onEndReached={search.loadMore}
        onEndReachedThreshold={0.5}
        keyboardShouldPersistTaps="handled"
        keyboardDismissMode="on-drag"
        refreshControl={
          <RefreshControl refreshing={search.refreshing} onRefresh={search.refresh} colors={[colors.amber500]} />
        }
      />
    </View>
  );
}

function Separator() {
  return <View style={styles.separator} />;
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.cream50 },
  filters: {
    gap: 8,
    paddingTop: 12,
    paddingBottom: 8,
    backgroundColor: colors.white,
    borderBottomWidth: 1,
    borderBottomColor: colors.stone100,
  },
  searchBox: {
    marginHorizontal: 16,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    minHeight: 44,
    paddingHorizontal: 12,
    borderRadius: 14,
    backgroundColor: colors.stone100,
  },
  searchInput: { flex: 1, fontSize: 15, color: colors.stone800, paddingVertical: 8 },
  chips: { paddingHorizontal: 16, gap: 6, alignItems: 'center' },
  chip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    minHeight: 34,
    paddingHorizontal: 12,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.stone200,
    backgroundColor: colors.white,
  },
  chipSelected: { backgroundColor: colors.amber500, borderColor: colors.amber500 },
  chipText: { fontSize: 13, fontWeight: '600', color: colors.stone600 },
  chipTextSelected: { color: colors.white },
  divider: { width: 1, height: 20, backgroundColor: colors.stone200, marginHorizontal: 4 },
  list: { padding: 16, paddingTop: 8, flexGrow: 1 },
  listHeader: { gap: 8, paddingBottom: 8 },
  info: { fontSize: 12, lineHeight: 17, color: colors.stone500 },
  warning: { fontSize: 12, lineHeight: 17, color: colors.amber700 },
  petName: { fontWeight: '800', color: colors.amber600 },
  verifiedRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    padding: 12,
    borderRadius: 16,
    backgroundColor: colors.white,
  },
  verifiedText: { flex: 1, gap: 2 },
  verifiedLabel: { fontSize: 13, fontWeight: '700', color: colors.stone700 },
  count: { fontSize: 12, color: colors.stone500 },
  separator: { height: 10 },
  state: { alignItems: 'center', paddingVertical: 48, gap: 10 },
  stateTitle: { fontSize: 16, fontWeight: '800', color: colors.stone700 },
  stateText: { fontSize: 13, color: colors.stone500, textAlign: 'center' },
  errorText: { fontSize: 14, color: colors.rose500, textAlign: 'center' },
  retry: { paddingHorizontal: 18, paddingVertical: 10, borderRadius: 12, backgroundColor: colors.amber500 },
  retryText: { color: colors.white, fontWeight: '700' },
  footer: { paddingVertical: 16 },
  source: { fontSize: 11, color: colors.stone400, textAlign: 'center' },
});

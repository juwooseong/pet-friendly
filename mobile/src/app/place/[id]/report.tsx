import Ionicons from '@expo/vector-icons/Ionicons';
import { router, Stack, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api } from '@/api/client';
import { useSession } from '@/auth/useSession';
import { Choice } from '@/components/Choice';
import { ErrorBox, Field, PrimaryButton } from '@/components/form';
import { reportsChanged } from '@/data/changeSignal';
import { errorMessage } from '@/data/useApiData';
import { buildReportRequest, formFromPlace, REPORT_TYPE_LABEL, reportTypesFor, type ReportForm, type TriState } from '@/my/reportRules';
import { isServiceCategory, SIZES } from '@/places/format';
import { usePlaceDetail } from '@/places/usePlaceDetail';
import { colors } from '@/theme/colors';
import type { PlaceDetail, SizeCategory } from '@/types/place';
import type { ReportType } from '@/types/report';

/**
 * 정보 수정 제보 (TSK-APP-007, 웹 PlaceReportPage와 같음, ADR-018): 동반 조건 · 전화·운영시간 · 폐업·동반 중단.
 * 지금 값을 미리 채워 두고 달라진 칸만 보낸다. 관리자가 확인한 뒤에만 장소에 반영된다.
 */
export default function PlaceReportScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const session = useSession();
  const { state, loading } = usePlaceDetail(id);

  let body: React.ReactNode;
  if (!session) {
    body = (
      <View style={styles.center}>
        <Text style={styles.centerText}>제보는 로그인한 뒤 보낼 수 있어요.</Text>
        <PrimaryButton title="로그인" onPress={() => router.push('/login')} />
      </View>
    );
  } else if (loading) {
    body = (
      <View style={styles.center}>
        <ActivityIndicator color={colors.amber500} />
      </View>
    );
  } else if (state?.status !== 'ok') {
    body = (
      <View style={styles.center}>
        <Text style={styles.centerText}>
          {state?.status === 'error' ? state.message : '장소 정보를 찾을 수 없어요.'}
        </Text>
      </View>
    );
  } else {
    body = <ReportFormBody place={state.place} />;
  }

  return (
    <>
      <Stack.Screen options={{ title: '정보 수정 제보' }} />
      {body}
    </>
  );
}

const TRI_ROWS: { key: 'indoor' | 'outdoor' | 'leashFree'; label: string; yes: string; no: string }[] = [
  { key: 'indoor', label: '실내 동반', yes: '가능', no: '불가' },
  { key: 'outdoor', label: '야외 동반', yes: '가능', no: '불가' },
  { key: 'leashFree', label: '목줄 프리존', yes: '있음', no: '없음' },
];
const TRI_VALUES: TriState[] = [true, false, null];

function ReportFormBody({ place }: { place: PlaceDetail }) {
  const insets = useSafeAreaInsets();
  const types = reportTypesFor(isServiceCategory(place.category));
  const [type, setType] = useState<ReportType>(types[0]);
  const [form, setForm] = useState<ReportForm>(() => formFromPlace(place));
  const [description, setDescription] = useState('');
  const [problem, setProblem] = useState('');
  const [error, setError] = useState('');
  const [sending, setSending] = useState(false);
  const [sent, setSent] = useState(false);
  const update = (patch: Partial<ReportForm>) => setForm((f) => ({ ...f, ...patch }));
  const toggleSize = (size: SizeCategory) =>
    update({ sizes: form.sizes.includes(size) ? form.sizes.filter((s) => s !== size) : [...form.sizes, size] });

  const submit = async () => {
    setError('');
    const request = buildReportRequest(type, form, place, description);
    if (typeof request === 'string') {
      setProblem(request);
      return;
    }
    setProblem('');
    if (sending) return;
    setSending(true);
    try {
      await api.post(`/places/${place.id}/reports`, request);
      reportsChanged.notify();
      setSent(true);
    } catch (err) {
      setError(errorMessage(err, '제보를 보내지 못했어요. 잠시 후 다시 시도해 주세요.'));
    } finally {
      setSending(false);
    }
  };

  if (sent) {
    return (
      <View style={styles.center}>
        <Ionicons name="checkmark-circle" size={48} color={colors.mint500} />
        <Text style={styles.thanksTitle}>제보를 받았어요. 고마워요!</Text>
        <Text style={styles.centerText}>관리자가 확인한 뒤에 장소 정보에 반영돼요. 결과는 마이 → 내 제보에서 볼 수 있어요.</Text>
        <PrimaryButton title="장소로 돌아가기" onPress={() => router.back()} />
        <Text onPress={() => router.replace('/my-reports')} accessibilityRole="link" style={styles.link}>
          내 제보 보기
        </Text>
      </View>
    );
  }

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView
        style={styles.screen}
        contentContainerStyle={[styles.content, { paddingBottom: insets.bottom + 32 }]}
        keyboardShouldPersistTaps="handled"
      >
        <Text style={styles.place}>{place.name}</Text>
        <Text style={styles.hint}>달라진 칸만 고쳐 주세요. 관리자가 확인한 뒤에 반영돼요.</Text>
        {error ? <ErrorBox message={error} /> : null}

        <View style={styles.block}>
          <Text style={styles.label}>제보 종류</Text>
          <View style={styles.chips}>
            {types.map((option) => (
              <Choice
                key={option}
                label={REPORT_TYPE_LABEL[option]}
                selected={type === option}
                onPress={() => {
                  setType(option);
                  setProblem('');
                }}
              />
            ))}
          </View>
        </View>

        {type === 'POLICY' ? (
          <View style={styles.group} testID="report-policy-form">
            <View style={styles.block}>
              <Text style={styles.label}>함께 갈 수 있는 크기</Text>
              <View style={styles.chips}>
                {SIZES.map((size) => (
                  <Choice
                    key={size.value}
                    role="checkbox"
                    label={size.label}
                    selected={form.sizes.includes(size.value)}
                    onPress={() => toggleSize(size.value)}
                  />
                ))}
              </View>
            </View>
            <Field
              label="최대 체중 (kg)"
              value={form.maxWeight}
              onChangeText={(maxWeight) => update({ maxWeight })}
              keyboardType="decimal-pad"
              placeholder="모르면 비워 두세요"
            />
            {TRI_ROWS.map((row) => (
              <View key={row.key} style={styles.triRow} accessibilityRole="radiogroup" accessibilityLabel={row.label}>
                <Text style={styles.triLabel}>{row.label}</Text>
                <View style={styles.chips}>
                  {TRI_VALUES.map((value) => (
                    <Choice
                      key={String(value)}
                      label={value === null ? '모름' : value ? row.yes : row.no}
                      selected={form[row.key] === value}
                      onPress={() => update({ [row.key]: value })}
                    />
                  ))}
                </View>
              </View>
            ))}
          </View>
        ) : type === 'INFO' ? (
          <View style={styles.group} testID="report-info-form">
            <Field
              label="전화번호"
              value={form.phone}
              onChangeText={(phone) => update({ phone })}
              keyboardType="phone-pad"
              maxLength={30}
            />
            <View style={styles.block}>
              <Text style={styles.label}>운영시간</Text>
              <TextInput
                value={form.operatingHours}
                onChangeText={(operatingHours) => update({ operatingHours })}
                maxLength={500}
                multiline
                textAlignVertical="top"
                accessibilityLabel="운영시간"
                style={styles.textarea}
              />
            </View>
          </View>
        ) : (
          <Text style={styles.closedNote} testID="report-closed-note">
            문을 닫았거나 더 이상 반려동물과 함께 갈 수 없는 곳이라면 알려 주세요. 확인되면 검색·지도에서 숨겨요.
          </Text>
        )}

        <View style={styles.block}>
          <Text style={styles.label}>설명 (선택)</Text>
          <TextInput
            value={description}
            onChangeText={setDescription}
            maxLength={500}
            multiline
            textAlignVertical="top"
            placeholder="언제, 어떻게 확인하셨는지 적어 주시면 빨리 반영할 수 있어요."
            placeholderTextColor={colors.stone400}
            accessibilityLabel="설명"
            style={styles.textarea}
          />
        </View>

        {problem ? (
          <Text style={styles.problem} accessibilityLiveRegion="polite">
            {problem}
          </Text>
        ) : null}
        <PrimaryButton title="제보 보내기" onPress={submit} loading={sending} />
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  screen: { flex: 1, backgroundColor: colors.cream50 },
  content: { padding: 16, gap: 16 },
  center: { flex: 1, alignItems: 'stretch', justifyContent: 'center', gap: 12, padding: 24, backgroundColor: colors.cream50 },
  centerText: { fontSize: 14, lineHeight: 20, color: colors.stone600, textAlign: 'center' },
  thanksTitle: { fontSize: 18, fontWeight: '800', color: colors.stone800, textAlign: 'center' },
  link: { alignSelf: 'center', fontSize: 14, fontWeight: '800', color: colors.amber600, paddingVertical: 8 },
  place: { fontSize: 18, fontWeight: '800', color: colors.stone800 },
  hint: { fontSize: 12, color: colors.stone500 },
  group: { gap: 14 },
  block: { gap: 8 },
  label: { fontSize: 14, fontWeight: '700', color: colors.stone700 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  triRow: { gap: 6 },
  triLabel: { fontSize: 13, fontWeight: '700', color: colors.stone700 },
  textarea: {
    minHeight: 96,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: colors.stone200,
    backgroundColor: colors.white,
    padding: 12,
    fontSize: 15,
    lineHeight: 22,
    color: colors.stone800,
  },
  closedNote: {
    fontSize: 13,
    lineHeight: 20,
    color: colors.stone600,
    backgroundColor: colors.white,
    borderRadius: 14,
    padding: 12,
  },
  problem: { fontSize: 13, color: colors.rose500 },
});

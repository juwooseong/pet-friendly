import { router, Stack, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator, KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Switch, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api } from '@/api/client';
import { Choice } from '@/components/Choice';
import { ErrorBox, Field, PrimaryButton } from '@/components/form';
import { petsChanged } from '@/data/changeSignal';
import { errorMessage } from '@/data/useApiData';
import { emptyPetForm, GENDER_OPTIONS, parseWeight, petFormErrors, petFormFrom, petRequest, sizeFromWeight, type PetForm } from '@/my/petRules';
import { usePets } from '@/my/useMy';
import { sizeLabel } from '@/places/format';
import { colors } from '@/theme/colors';
import type { Pet } from '@/types/place';

/** 반려동물 등록·수정 (TSK-APP-007, 웹 PetPage 폼과 같은 칸). petId가 있으면 수정 */
export default function PetFormScreen() {
  const { petId } = useLocalSearchParams<{ petId?: string }>();
  const { pets, loading, error } = usePets();
  const pet = petId ? (pets.find((p) => p.id === petId) ?? null) : null;

  let body: React.ReactNode;
  if (petId && loading) {
    body = (
      <View style={styles.center}>
        <ActivityIndicator color={colors.amber500} />
      </View>
    );
  } else if (petId && !pet) {
    body = (
      <View style={styles.center}>
        <Text style={styles.centerText}>{error || '반려동물을 찾지 못했어요. 이미 지워졌을 수 있어요.'}</Text>
      </View>
    );
  } else {
    body = <PetFormBody key={pet?.id ?? 'new'} pet={pet} />;
  }

  return (
    <>
      <Stack.Screen options={{ title: petId ? '반려동물 수정' : '반려동물 등록' }} />
      {body}
    </>
  );
}

function PetFormBody({ pet }: { pet: Pet | null }) {
  const insets = useSafeAreaInsets();
  const [form, setForm] = useState<PetForm>(() => (pet ? petFormFrom(pet) : emptyPetForm()));
  const [errors, setErrors] = useState<Partial<Record<keyof PetForm, string>>>({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);
  const update = (patch: Partial<PetForm>) => {
    setForm((f) => ({ ...f, ...patch }));
    // 고친 칸의 안내는 지운다 (다시 저장할 때 다시 확인)
    setErrors((e) => {
      const next = { ...e };
      for (const key of Object.keys(patch) as (keyof PetForm)[]) delete next[key];
      return next;
    });
  };
  const weight = parseWeight(form.weightKg);

  const submit = async () => {
    const next = petFormErrors(form);
    setErrors(next);
    setFormError('');
    if (Object.keys(next).length > 0 || saving) return;
    setSaving(true);
    try {
      const body = petRequest(form, pet?.photoUrl ?? null);
      if (pet) await api.put(`/pets/${pet.id}`, body);
      else await api.post('/pets', body);
      petsChanged.notify();
      router.back();
    } catch (err) {
      setFormError(errorMessage(err, pet ? '반려동물 정보를 고치지 못했어요.' : '반려동물을 등록하지 못했어요.'));
      setSaving(false);
    }
  };

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView
        style={styles.screen}
        contentContainerStyle={[styles.content, { paddingBottom: insets.bottom + 32 }]}
        keyboardShouldPersistTaps="handled"
      >
        {formError ? <ErrorBox message={formError} /> : null}
        <Field label="이름" value={form.name} onChangeText={(name) => update({ name })} maxLength={100} error={errors.name} />
        <Field
          label="품종"
          value={form.breed}
          onChangeText={(breed) => update({ breed })}
          placeholder="예: 말티즈, 믹스"
          maxLength={100}
          error={errors.breed}
        />
        <View style={styles.block}>
          <Text style={styles.label}>성별</Text>
          <View style={styles.chips}>
            {GENDER_OPTIONS.map((option) => (
              <Choice
                key={option.value}
                label={option.label}
                selected={form.gender === option.value}
                onPress={() => update({ gender: option.value })}
              />
            ))}
          </View>
        </View>
        <Field
          label="체중 (kg)"
          value={form.weightKg}
          onChangeText={(weightKg) => update({ weightKg })}
          keyboardType="decimal-pad"
          placeholder="예: 4.5"
          error={errors.weightKg}
          hint={weight !== null && weight >= 0.1 ? `${sizeLabel(sizeFromWeight(weight))}으로 등록돼요 (10kg 이하 소형, 20kg 이하 중형)` : undefined}
          hintTone="ok"
        />
        <Field
          label="생년월일 (선택)"
          value={form.birthDate}
          onChangeText={(birthDate) => update({ birthDate })}
          placeholder="예: 2020-05-01"
          keyboardType="numbers-and-punctuation"
          maxLength={10}
          error={errors.birthDate}
        />
        <View style={styles.switchRow}>
          <Text style={styles.label}>중성화했어요</Text>
          <Switch
            value={form.neutered}
            onValueChange={(neutered) => update({ neutered })}
            accessibilityLabel="중성화"
            trackColor={{ true: colors.amber500, false: colors.stone200 }}
            thumbColor={colors.white}
          />
        </View>
        <PrimaryButton title={pet ? '저장' : '등록'} onPress={submit} loading={saving} />
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  screen: { flex: 1, backgroundColor: colors.cream50 },
  content: { padding: 20, gap: 16 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 24, backgroundColor: colors.cream50 },
  centerText: { fontSize: 14, color: colors.stone600, textAlign: 'center' },
  block: { gap: 8 },
  label: { fontSize: 14, fontWeight: '700', color: colors.stone700 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  switchRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
});

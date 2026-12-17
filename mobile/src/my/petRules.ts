import type { Pet, PetGender, SizeCategory } from '@/types/place';

/**
 * 반려동물 등록·수정 규칙 (TSK-APP-007, 웹 PetPage와 같음). 크기는 서버가 체중으로 정한다.
 */

export const GENDER_OPTIONS: { value: PetGender; label: string }[] = [
  { value: 'MALE', label: '남아' },
  { value: 'FEMALE', label: '여아' },
];

export const genderLabel = (gender: PetGender) => (gender === 'MALE' ? '남아' : '여아');

/** 서버 PetSizeCategory.fromWeight와 같다: 10kg 이하 소형, 20kg 이하 중형, 그 위 대형 */
export function sizeFromWeight(weightKg: number): SizeCategory {
  if (weightKg <= 10) return 'SMALL';
  if (weightKg <= 20) return 'MEDIUM';
  return 'LARGE';
}

export interface PetForm {
  name: string;
  breed: string;
  gender: PetGender;
  /** YYYY-MM-DD 또는 빈 칸 */
  birthDate: string;
  weightKg: string;
  neutered: boolean;
}

export function emptyPetForm(): PetForm {
  return { name: '', breed: '', gender: 'MALE', birthDate: '', weightKg: '', neutered: false };
}

export function petFormFrom(pet: Pet): PetForm {
  return {
    name: pet.name,
    breed: pet.breed,
    gender: pet.gender,
    birthDate: pet.birthDate ?? '',
    weightKg: String(pet.weightKg),
    neutered: pet.neutered,
  };
}

/** 입력한 체중 (쉼표도 소수점으로). 숫자가 아니면 null */
export function parseWeight(text: string): number | null {
  const value = Number(text.trim().replace(',', '.'));
  return text.trim() !== '' && Number.isFinite(value) ? value : null;
}

/** 생년월일: 빈 칸이거나 있는 날짜(오늘까지) */
function birthDateProblem(text: string, today: Date): string {
  const value = text.trim();
  if (!value) return '';
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (!match) return '생년월일은 2020-05-01처럼 적어 주세요.';
  const [year, month, day] = [Number(match[1]), Number(match[2]), Number(match[3])];
  const date = new Date(year, month - 1, day);
  if (date.getFullYear() !== year || date.getMonth() !== month - 1 || date.getDate() !== day) {
    return '있는 날짜로 적어 주세요.';
  }
  const endOfToday = new Date(today.getFullYear(), today.getMonth(), today.getDate());
  if (date > endOfToday) return '생년월일은 오늘보다 뒤일 수 없어요.';
  return '';
}

/** 칸별 안내 (없으면 빈 객체) */
export function petFormErrors(form: PetForm, today = new Date()): Partial<Record<keyof PetForm, string>> {
  const errors: Partial<Record<keyof PetForm, string>> = {};
  if (!form.name.trim()) errors.name = '이름을 적어 주세요.';
  else if (form.name.trim().length > 100) errors.name = '이름은 100자까지 쓸 수 있어요.';
  if (!form.breed.trim()) errors.breed = '품종을 적어 주세요. 모르면 "믹스"도 좋아요.';
  else if (form.breed.trim().length > 100) errors.breed = '품종은 100자까지 쓸 수 있어요.';
  const weight = parseWeight(form.weightKg);
  if (weight === null || weight < 0.1) errors.weightKg = '체중을 0.1kg 이상으로 적어 주세요.';
  const birth = birthDateProblem(form.birthDate, today);
  if (birth) errors.birthDate = birth;
  return errors;
}

/** POST /pets, PUT /pets/{id} 본문. 사진은 웹에서만 고른다(있으면 그대로 둔다) */
export function petRequest(form: PetForm, photoUrl: string | null = null) {
  return {
    name: form.name.trim(),
    breed: form.breed.trim(),
    gender: form.gender,
    birthDate: form.birthDate.trim() || null,
    weightKg: parseWeight(form.weightKg),
    neutered: form.neutered,
    photoUrl,
  };
}

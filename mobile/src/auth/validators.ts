/**
 * 입력 검사 (웹 frontend/src/utils/validators.ts와 같은 규칙).
 * 비밀번호는 백엔드 com.petspot.global.util.PasswordPolicy.REGEX와 같다 - 바꿀 때는 함께 바꾼다.
 */
const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,100}$/;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export const PASSWORD_RULE_MESSAGE = '비밀번호는 8자 이상, 영문/숫자/특수문자를 모두 포함해야 합니다.';
export const NICKNAME_MIN_LENGTH = 2;
export const NICKNAME_MAX_LENGTH = 50;

export function isValidPassword(password: string): boolean {
  return PASSWORD_PATTERN.test(password);
}

export function isValidEmail(email: string): boolean {
  return EMAIL_PATTERN.test(email.trim());
}

export function isValidNickname(nickname: string): boolean {
  const length = nickname.trim().length;
  return length >= NICKNAME_MIN_LENGTH && length <= NICKNAME_MAX_LENGTH;
}

/** 인증 API 모양 (백엔드 com.petspot.api.auth.dto, TSK-BE-048) */
export type UserRole = 'USER' | 'ADMIN';

export interface AuthUser {
  id: string;
  email: string;
  nickname: string;
  avatarUrl: string | null;
  role: UserRole;
}

/** POST /auth/login, POST /auth/refresh 응답 */
export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  refreshToken: string;
  refreshExpiresIn: number;
  requiresPasswordChange: boolean;
  user: AuthUser;
}

/** PATCH /auth/password 응답 */
export interface ChangePasswordResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  refreshToken: string;
  refreshExpiresIn: number;
}

export interface Availability {
  available: boolean;
}

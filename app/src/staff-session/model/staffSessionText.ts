import type { StaffSignInErrorCode } from '../api/staffAuthApi'

// Texts the staff of the complex reads to sign in and in the navigation of the complex web.

export const STAFF_SESSION_TEXT = {
  signInTitle: 'Iniciar sesión',
  signInIntro: (complex: string) => `Entra a la gestión de ${complex}.`,
  email: 'Correo',
  password: 'Contraseña',
  emailMissing: 'Escribe tu correo.',
  passwordMissing: 'Escribe tu contraseña.',
  submit: 'Iniciar sesión',
  submitting: 'Ingresando…',
  signInFailedTitle: 'No pudimos iniciar sesión',
  sessionExpired: 'Tu sesión terminó. Inicia sesión otra vez.',
  navigationLabel: 'Gestión del complejo',
  home: 'Inicio',
  publicProfile: 'Perfil público',
  signOut: 'Cerrar sesión',
  noAccessTitle: 'No tienes acceso a esta sección',
  noAccessText: 'Pide al propietario del complejo que te dé acceso.',
} as const

export const SIGN_IN_ERROR_TEXT: Record<StaffSignInErrorCode, string> = {
  INVALID_CREDENTIALS: 'El correo o la contraseña no son correctos.',
  TENANT_UNAVAILABLE: 'Este complejo no está disponible por ahora.',
  NETWORK_ERROR: 'Revisa tu conexión e inténtalo de nuevo.',
  UNEXPECTED_RESPONSE: 'Algo falló de nuestro lado. Inténtalo de nuevo.',
}

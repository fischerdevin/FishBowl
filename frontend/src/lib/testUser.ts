import type { User } from './api'

/** A user for tests, with an ordinary password account unless told otherwise. */
export const testUser = (change: Partial<User> = {}): User => ({
  id: 1,
  email: 'ana@example.com',
  username: 'Ana',
  emailVerified: true,
  pendingEmail: null,
  hasPassword: true,
  googleConnected: false,
  passwordLocked: false,
  avatar: null,
  ...change,
})

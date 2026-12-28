import type { User } from './api'

export const MAX_USERNAME_LENGTH = 30

/** For logging in, someone types either one. Usernames can't contain an @. */
export const isEmail = (login: string) => login.includes('@')

/** The username, or the start of the email for an account that hasn't chosen one. */
export const displayName = (user: Pick<User, 'username' | 'email'>) => user.username || user.email.split('@')[0]!

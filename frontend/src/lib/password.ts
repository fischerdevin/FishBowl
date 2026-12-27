export const MIN_PASSWORD_LENGTH = 8

export interface PasswordChange {
  currentPassword: string
  newPassword: string
  confirmation: string
}

/** Problems to show before sending a change. The server checks everything but the confirmation again. */
export function passwordProblems({ currentPassword, newPassword, confirmation }: PasswordChange) {
  const problems: Partial<PasswordChange> = {}
  if (!currentPassword) problems.currentPassword = 'Enter your current password'
  if (newPassword.length < MIN_PASSWORD_LENGTH) {
    problems.newPassword = `Use at least ${MIN_PASSWORD_LENGTH} characters`
  } else if (newPassword === currentPassword) {
    problems.newPassword = "Choose a password that's different from your current one"
  } else if (confirmation !== newPassword) {
    problems.confirmation = "The new passwords don't match"
  }
  return problems
}

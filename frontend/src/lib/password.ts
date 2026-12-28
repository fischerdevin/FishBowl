export const MIN_PASSWORD_LENGTH = 8

export interface NewPassword {
  newPassword: string
  confirmation: string
}

export interface PasswordChange extends NewPassword {
  currentPassword: string
}

/** Problems to show before sending a new password. The server checks everything but the confirmation again. */
export function newPasswordProblems({ newPassword, confirmation }: NewPassword) {
  const problems: Partial<NewPassword> = {}
  if (newPassword.length < MIN_PASSWORD_LENGTH) {
    problems.newPassword = `Use at least ${MIN_PASSWORD_LENGTH} characters`
  } else if (confirmation !== newPassword) {
    problems.confirmation = "The new passwords don't match"
  }
  return problems
}

/** The same for changing a password, which also needs the current one. */
export function passwordProblems({ currentPassword, ...change }: PasswordChange) {
  const problems: Partial<PasswordChange> = newPasswordProblems(change)
  if (!problems.newPassword && change.newPassword === currentPassword) {
    return { newPassword: "Choose a password that's different from your current one" }
  }
  return currentPassword ? problems : { currentPassword: 'Enter your current password', ...problems }
}

/** Opens Google's page, then comes back to a page of this app. */
export const googleUrl = (returnTo: string) => `/api/auth/oauth2/google?${new URLSearchParams({ returnTo })}`

const problems: Record<string, string> = {
  account_exists:
    'A Fishbowl account already uses this email. Log in to it with your password, then connect Google in Settings.',
  unverified_email: "Google hasn't verified the email on that account, so it can't be used here.",
  cancelled: 'Google sign-in was cancelled.',
  already_connected: 'A different Google account is already connected. Disconnect it first.',
  connected_elsewhere: 'That Google account is already connected to another Fishbowl account.',
  confirm_email: 'Confirm your email address first, or choose the Google account that uses the same address.',
  different_account: "That isn't the Google account connected here. Try again with the connected one.",
  locked: "Google can't be connected to this test account.",
}

const successes: Record<string, string> = {
  connected: 'Google is connected. You can use it to log in from now on.',
  confirmed: 'Thanks, that was the right account. You can make your change now.',
}

/** What happened at Google, from the code the API adds to the address. */
export function googleResult(search: string): { ok: boolean; message: string } | null {
  const code = new URLSearchParams(search).get('google')
  if (!code) return null
  const success = successes[code]
  return success
    ? { ok: true, message: success }
    : { ok: false, message: problems[code] ?? "Google sign-in didn't work. Try again." }
}

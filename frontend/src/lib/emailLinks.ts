import { ApiError } from './api'

/** The token in a link from an email. It follows the #, so the browser never sends it as part of an address. */
export const linkToken = (hash: string) => new URLSearchParams(hash.slice(1)).get('token')

const problems: Record<string, string> = {
  expired: 'This link has expired.',
  used: 'This link has already been used.',
  superseded: 'This link was replaced by a newer link or a later change to the account, so it no longer works.',
  invalid: "This link isn't valid. Check that you opened the whole link from the email.",
  email_taken: "Another account now uses this address, so it can't be confirmed here.",
}

/** Why a link was refused, or null if something else went wrong. */
export const linkProblem = (error: unknown) =>
  (error instanceof ApiError && error.reason && problems[error.reason]) || null

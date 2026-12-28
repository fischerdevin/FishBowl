import type { Location } from 'react-router'

const localPage = /^\/(?:(?:transactions|budgets|settings|receipts|insights|recurring)\/?)?(?:[?#]|$)/i

/**
 * The page to open after logging in, such as a bookmarked filter. It's kept in the router's state, or in the address
 * after coming back from Google without being logged in.
 */
export function returnTo(location: Pick<Location, 'state' | 'search'>): string {
  const destination = location.state?.returnTo ?? new URLSearchParams(location.search).get('returnTo')
  return typeof destination === 'string' && localPage.test(destination) ? destination : '/'
}

/**
 * What to remember when someone has to log in to see a page. Settings isn't worth going back to: it's usually just
 * where they were when the session ended, so they start on the dashboard.
 */
export const pageToReopen = ({ pathname, search, hash }: Pick<Location, 'pathname' | 'search' | 'hash'>) =>
  /^\/settings\/?$/i.test(pathname) ? '/' : pathname + search + hash

import type { QueryClient } from '@tanstack/react-query'

/** Shows the login page and forgets everything loaded for the user who was signed in. */
export function endSession(queryClient: QueryClient) {
  queryClient.setQueryData(['me'], null)
  queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== 'me' })
}

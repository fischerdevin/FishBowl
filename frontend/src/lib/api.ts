export interface User {
  id: number
  email: string
}

export interface Category {
  id: number
  name: string
}

export type PaymentMethod = 'CREDIT_CARD' | 'DEBIT_CARD' | 'CASH' | 'BANK_TRANSFER' | 'OTHER'

export interface Transaction {
  id: number
  merchant: string
  amount: number
  /** yyyy-mm-dd */
  date: string
  category: Category
  paymentMethod: PaymentMethod
  source: 'MANUAL' | 'RECEIPT'
  notes: string | null
}

export interface TransactionInput {
  merchant: string
  /** Sent as text so that the amount never passes through floating point. */
  amount: string
  date: string
  categoryId: number | null
  paymentMethod: PaymentMethod
  notes: string
}

export interface TransactionPage {
  items: Transaction[]
  page: number
  totalPages: number
  totalItems: number
}

export interface TrendPoint {
  day: number
  current: number | null
  previous: number | null
}

export interface Dashboard {
  month: string
  total: number
  transactionCount: number
  previousTotal: number
  previousTotalToDate: number
  categories: { category: Category; total: number; transactionCount: number }[]
  trend: TrendPoint[]
  recent: Transaction[]
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    /** Messages by field name, for showing next to form fields. */
    readonly fields: Record<string, string> = {},
  ) {
    super(`Request failed with status ${status}`)
  }
}

function csrfToken() {
  return document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] ?? ''
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (method !== 'GET') headers['X-XSRF-TOKEN'] = decodeURIComponent(csrfToken())
  let payload: BodyInit | undefined
  if (body instanceof URLSearchParams) {
    payload = body
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  const response = await fetch(`/api${path}`, { method, headers, body: payload })
  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    throw new ApiError(response.status, problem?.errors)
  }
  return (response.status === 204 ? undefined : await response.json()) as T
}

export const api = {
  /** The signed-in user, or null. */
  me: () =>
    request<User>('GET', '/auth/me').catch((error: unknown) => {
      if (error instanceof ApiError && error.status === 401) return null
      throw error
    }),
  register: (email: string, password: string) => request<User>('POST', '/auth/register', { email, password }),
  login: (email: string, password: string) =>
    request<void>('POST', '/auth/login', new URLSearchParams({ email, password })),
  logout: () => request<void>('POST', '/auth/logout'),
  categories: () => request<Category[]>('GET', '/categories'),
  dashboard: (month: string, today: string) =>
    request<Dashboard>('GET', `/dashboard?${new URLSearchParams({ month, today })}`),
  transactions: (filters: URLSearchParams) => request<TransactionPage>('GET', `/transactions?${filters}`),
  createTransaction: (input: TransactionInput) => request<Transaction>('POST', '/transactions', input),
  updateTransaction: (id: number, input: TransactionInput) =>
    request<Transaction>('PUT', `/transactions/${id}`, input),
  deleteTransaction: (id: number) => request<void>('DELETE', `/transactions/${id}`),
}

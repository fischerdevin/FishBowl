import type { Card, CardInput, PaymentMethod, Transaction } from './api'
import { isPaymentMethod, paymentMethods } from './format'

export const MAX_CARD_NAME = 40
const MAX_DIGITS = 4

/** Problems to show before sending a card. The server applies the same rules. */
export function cardProblems({ name }: CardInput) {
  const problems: Record<string, string> = {}
  if (!name.trim()) problems.name = 'Enter a name for the card'
  else if ((name.match(/\p{Nd}/gu)?.length ?? 0) > MAX_DIGITS) {
    problems.name = `Use a name with ${MAX_DIGITS} digits at most, not the card number`
  }
  return problems
}

export interface OptionGroup {
  /** Groups without a label show their options on their own. */
  label?: string
  options: { value: string; label: string }[]
}

const CARD = 'card:'
export const cardValue = (id: number) => `${CARD}${id}`

/** Reads the value of an option: a saved card, or one of the general payment methods. */
export function readPaidWith(value: string): { cardId: number | null; paymentMethod: PaymentMethod | null } {
  if (value.startsWith(CARD)) return { cardId: Number(value.slice(CARD.length)), paymentMethod: null }
  return { cardId: null, paymentMethod: isPaymentMethod(value) ? value : null }
}

const cardOption = (card: Card) => ({
  value: cardValue(card.id),
  label: card.removed ? `${card.name} (removed)` : card.name,
})
const methodOption = (method: PaymentMethod) => ({ value: method, label: paymentMethods[method] })

/** What an expense can be paid with. A removed card is offered only to the expense that already has it. */
export function paidWithOptions(cards: Card[], transaction: Transaction | null): OptionGroup[] {
  const current = transaction?.card
  const offered = cards.filter((card) => !card.removed || card.id === current?.id)
  if (transaction && current && !offered.some((card) => card.id === current.id)) {
    // The cards haven't loaded, but the expense says enough about its own.
    const type = transaction.paymentMethod === 'DEBIT_CARD' ? 'DEBIT' : 'CREDIT'
    offered.push({ ...current, type, removed: false, used: true })
  }
  const general = (Object.keys(paymentMethods) as PaymentMethod[]).map(methodOption)
  if (offered.length === 0) return [{ options: general }]
  return [
    { label: 'Credit cards', options: offered.filter((card) => card.type === 'CREDIT').map(cardOption) },
    { label: 'Debit cards', options: offered.filter((card) => card.type === 'DEBIT').map(cardOption) },
    { label: 'Other options', options: general },
  ].filter((group) => group.options.length > 0)
}

/** Every payment type to filter by, with each card under the type it belongs to. */
export function paymentFilterOptions(cards: Card[]): OptionGroup[] {
  const typeOptions = (method: PaymentMethod, all: string, type: Card['type']) => [
    { value: method, label: all },
    ...cards.filter((card) => card.type === type).map(cardOption),
  ]
  const credit = typeOptions('CREDIT_CARD', 'All credit cards', 'CREDIT')
  const debit = typeOptions('DEBIT_CARD', 'All debit cards', 'DEBIT')
  const rest = (['CASH', 'BANK_TRANSFER', 'OTHER'] as const).map(methodOption)
  if (cards.length === 0) return [{ options: [...credit, ...debit, ...rest] }]
  return [
    { label: 'Credit cards', options: credit },
    { label: 'Debit cards', options: debit },
    { label: 'Other options', options: rest },
  ]
}

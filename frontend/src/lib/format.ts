import type { PaymentMethod } from './api'

const money = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })
const wholeMoney = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  maximumFractionDigits: 0,
})

export const formatMoney = (amount: number) => money.format(amount)
export const formatWholeMoney = (amount: number) => wholeMoney.format(amount)

export const paymentMethods: Record<PaymentMethod, string> = {
  CREDIT_CARD: 'Credit card',
  DEBIT_CARD: 'Debit card',
  CASH: 'Cash',
  BANK_TRANSFER: 'Bank transfer',
  OTHER: 'Other',
}

export const isPaymentMethod = (value: string | null): value is PaymentMethod =>
  value !== null && Object.hasOwn(paymentMethods, value)

/** Turns "$1,284.50" into "1284.50". Returns null when the text isn't a positive amount. */
export function parseAmount(text: string): string | null {
  const cleaned = text.trim().replace(/^\$\s*/, '')
  if (!/^(\d+|\d{1,3}(,\d{3})+)?(\.\d{1,2})?$/.test(cleaned)) return null
  const amount = cleaned.replaceAll(',', '')
  return Number(amount) > 0 ? amount : null
}

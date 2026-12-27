import { describe, expect, it } from 'vitest'
import type { Card, Transaction } from './api'
import { cardProblems, cardValue, paidWithOptions, paymentFilterOptions, readPaidWith } from './cards'

const flex: Card = { id: 1, name: 'Chase Flex', type: 'CREDIT', removed: false, used: true }
const bank: Card = { id: 2, name: 'US Bank', type: 'DEBIT', removed: false, used: false }
const old: Card = { id: 3, name: 'Old Visa', type: 'CREDIT', removed: true, used: true }
const cards = [flex, old, bank]

const expense = (card: Transaction['card'], paymentMethod: Transaction['paymentMethod'] = 'CREDIT_CARD') =>
  ({ card, paymentMethod }) as Transaction
const labels = (groups: ReturnType<typeof paidWithOptions>) =>
  groups.map((group) => [group.label, ...group.options.map((option) => option.label)])
const general = ['Credit card', 'Debit card', 'Cash', 'Bank transfer', 'Other']

describe('cardProblems', () => {
  it.each(['Chase Flex', 'Visa 4111'])('accepts %s', (name) =>
    expect(cardProblems({ name, type: 'CREDIT' })).toEqual({}),
  )
  it.each(['', '  ', '4111 1111 1111 1111', 'Visa 1-2-3-4-5'])('rejects "%s"', (name) =>
    expect(cardProblems({ name, type: 'CREDIT' })).toHaveProperty('name'),
  )
})

describe('paidWithOptions', () => {
  it('shows only the general choices without cards', () =>
    expect(labels(paidWithOptions([], null))).toEqual([[undefined, ...general]]))

  it('puts active cards first', () =>
    expect(labels(paidWithOptions(cards, null))).toEqual([
      ['Credit cards', 'Chase Flex'],
      ['Debit cards', 'US Bank'],
      ['Other options', ...general],
    ]))

  it('keeps a removed card for the expense that has it', () =>
    expect(labels(paidWithOptions(cards, expense({ id: 3, name: 'Old Visa' })))[0]).toEqual([
      'Credit cards',
      'Chase Flex',
      'Old Visa (removed)',
    ]))

  it("shows the expense's card before the cards load", () =>
    expect(labels(paidWithOptions([], expense({ id: 2, name: 'US Bank' }, 'DEBIT_CARD')))[0]).toEqual([
      'Debit cards',
      'US Bank',
    ]))
})

describe('paymentFilterOptions', () => {
  it('lists each card after its type, including removed ones', () =>
    expect(paymentFilterOptions(cards).flatMap((group) => group.options.map((option) => option.label))).toEqual([
      'All credit cards',
      'Chase Flex',
      'Old Visa (removed)',
      'All debit cards',
      'US Bank',
      'Cash',
      'Bank transfer',
      'Other',
    ]))
})

describe('readPaidWith', () => {
  it('reads a card', () => expect(readPaidWith(cardValue(7))).toEqual({ cardId: 7, paymentMethod: null }))
  it('reads a method', () => expect(readPaidWith('CASH')).toEqual({ cardId: null, paymentMethod: 'CASH' }))
  it('reads no choice', () => expect(readPaidWith('')).toEqual({ cardId: null, paymentMethod: null }))
})

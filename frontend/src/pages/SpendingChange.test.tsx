import { renderToStaticMarkup } from 'react-dom/server'
import { expect, it } from 'vitest'
import { SpendingChange } from './SpendingChange'

it.each([
  [-580.96, 580.96, 'text-green-700', 'down', 'Down', '$580.96', '(−100%)'],
  [191.25, 95, 'text-danger', 'up', 'Up', '$191.25', '(+201.32%)'],
  [5, 0, 'text-danger', 'up', 'Up', '$5.00', '(new spending)'],
] as const)('formats a change of %s against %s', (change, previous, color, arrow, word, amount, comparison) => {
  const html = renderToStaticMarkup(<SpendingChange change={change} previous={previous} />)
  for (const part of [color, amount, comparison]) expect(html).toContain(part)
  // The arrow is for the eye only, and the word is for screen readers only.
  expect(html).toMatch(new RegExp(`<svg[^>]*lucide-arrow-${arrow}[^>]*aria-hidden="true"|<svg[^>]*aria-hidden="true"[^>]*lucide-arrow-${arrow}`))
  expect(html).toContain(`<span class="sr-only">${word} </span>`)
  expect(html.split(word)).toHaveLength(2)
})

it('shows no arrow when nothing changed', () => {
  const html = renderToStaticMarkup(<SpendingChange change={0} previous={42} />)
  expect(html).toContain('Unchanged (0%)')
  expect(html).not.toContain('<svg')
})

it('gives no percentage when both amounts are $0', () => {
  const html = renderToStaticMarkup(<SpendingChange change={0} previous={0} />)
  expect(html).toContain('Unchanged')
  expect(html).not.toContain('%')
})

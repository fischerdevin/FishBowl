import { renderToStaticMarkup } from 'react-dom/server'
import { expect, it } from 'vitest'
import { budgetUse } from '../lib/budget'
import { BudgetBar, BudgetStatus } from './BudgetBar'

it.each([
  [50, 50, '50', '$50.00 of $100.00, 50% used, $50.00 left', null],
  [99.99, 0.01, '99.99', 'Almost used up, $99.99 of $100.00, 99.99% used, $0.01 left', 'Almost used up'],
  [100, 0, '100', 'At limit, $100.00 of $100.00, 100% used, $0.00 left', 'At limit'],
  [100.01, -0.01, '100', 'Over budget, $100.01 of $100.00, 100.01% used, $0.01 over', 'Over budget'],
])('describes $%d spent of $100 the same way to everyone', (spent, remaining, width, description, status) => {
  const progress = { amount: 100, spent, remaining }
  const bar = renderToStaticMarkup(<BudgetBar label="Overall budget" progress={progress} />)
  expect(bar).toContain(`aria-valuenow="${width}"`)
  expect(bar).toContain(`aria-valuetext="${description}"`)
  expect(bar).toContain(`width:${width}%`)

  const label = renderToStaticMarkup(<BudgetStatus status={budgetUse(progress)?.status} />)
  if (status) expect(label).toContain(status)
  else expect(label).toBe('')
})

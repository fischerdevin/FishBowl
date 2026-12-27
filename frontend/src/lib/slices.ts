import type { Dashboard } from './api'
import { categoryColor, hasOwnColor } from './categoryColor'

/** The slice for every category without a color of its own. All other slices are keyed by category id. */
export const REST = 'rest'

export type SliceKey = number | typeof REST

export interface Slice {
  key: SliceKey
  name: string
  total: number
  fill: string
  categoryIds: number[]
  /** The categories in a combined slice, or empty for a single category. */
  includes: string
}

/** The largest categories, with the ones that share the gray combined at the end. */
export function toSlices(categories: Dashboard['categories']): Slice[] {
  const slices: Slice[] = categories
    .filter(({ category }) => hasOwnColor(category.name))
    .map(({ category, total }) => ({
      key: category.id,
      name: category.name,
      total,
      fill: categoryColor(category.name),
      categoryIds: [category.id],
      includes: '',
    }))
  const rest = categories.filter(({ category }) => !hasOwnColor(category.name))
  const names = rest.map(({ category }) => category.name)
  if (rest.length > 0) {
    slices.push({
      key: REST,
      // Not "Other", which is a category too.
      name: names.length === 1 ? names[0]! : 'Other categories',
      total: rest.reduce((sum, { total }) => sum + total, 0),
      fill: categoryColor('Other'),
      categoryIds: rest.map(({ category }) => category.id),
      includes: names.length === 1 ? '' : names.join(', '),
    })
  }
  return slices
}

export interface Selection {
  month: string
  key: SliceKey
}

/** Selects a slice, or clears the selection when that slice is already selected. */
export const toggleSlice = (current: Selection | null, next: Selection): Selection | null =>
  current?.month === next.month && current.key === next.key ? null : next

/** A selection lasts only as long as its month is shown. */
export const keepForMonth = (selection: Selection | null, month: string) =>
  selection?.month === month ? selection : null

/** The filters that match a slice, for both the API and the Transactions page. */
export function sliceFilters(month: string, slice: Slice | undefined) {
  const filters = new URLSearchParams({ month })
  slice?.categoryIds.forEach((id) => filters.append('categoryId', String(id)))
  return filters
}

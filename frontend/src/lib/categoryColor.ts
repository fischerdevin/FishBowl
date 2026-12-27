const colors: Record<string, string> = {
  Groceries: 'var(--green)',
  Bills: 'var(--blue)',
  Gas: 'var(--purple)',
  Shopping: 'var(--yellow)',
  Dining: 'var(--pink)',
}

export const hasOwnColor = (category: string) => category in colors

/** Categories without a color of their own share the gray of "Other", so always show the name too. */
export const categoryColor = (category: string) => colors[category] ?? 'var(--gray)'

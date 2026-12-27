import type { OptionGroup } from '../lib/cards'

export function GroupedOptions({ groups }: { groups: OptionGroup[] }) {
  return groups.map(({ label, options }) => {
    const items = options.map((option) => (
      <option key={option.value} value={option.value}>
        {option.label}
      </option>
    ))
    return label ? (
      <optgroup key={label} label={label}>
        {items}
      </optgroup>
    ) : (
      items
    )
  })
}

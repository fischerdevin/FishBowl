import { Check } from 'lucide-react'
import { useId } from 'react'
import { avatarName, avatars } from '../lib/avatars'
import { Avatar } from './Avatar'

/** Radio buttons that look like the pictures they choose. */
export function AvatarPicker({
  labelledBy,
  email,
  value,
  onChange,
  size,
}: {
  /** The id of the element that names the group. */
  labelledBy: string
  email: string
  value: string | null
  onChange: (avatar: string | null) => void
  size?: string
}) {
  const name = useId()
  return (
    <div role="radiogroup" aria-labelledby={labelledBy} className="flex flex-wrap gap-2.5">
      {[null, ...avatars].map((avatar) => {
        const label = avatar ? avatarName(avatar) : 'Initials'
        return (
          <label key={label} title={label} className="relative cursor-pointer rounded-full">
            <input
              type="radio"
              name={name}
              aria-label={label}
              className="peer sr-only"
              checked={value === avatar}
              onChange={() => onChange(avatar)}
            />
            <span className="block rounded-full ring-primary ring-offset-2 ring-offset-surface outline-offset-4 outline-ink peer-checked:ring-2 peer-focus-visible:outline-2">
              <Avatar email={email} avatar={avatar} className={size} />
            </span>
            <span className="absolute -right-1 -bottom-1 hidden size-4.5 place-items-center rounded-full border-2 border-surface bg-primary text-white peer-checked:grid">
              <Check aria-hidden className="size-3" strokeWidth={4} />
            </span>
          </label>
        )
      })}
    </div>
  )
}

import { UserRound } from 'lucide-react'
import { useState } from 'react'
import { avatarUrl, initials } from '../lib/avatars'

/** A decorative round picture, or the user's initials when there is none or it doesn't load. */
export function Avatar({
  email,
  avatar,
  className = 'size-10',
}: {
  email: string
  avatar: string | null
  className?: string
}) {
  const [failed, setFailed] = useState<string | null>(null)
  if (avatar && avatar !== failed) {
    return (
      <img
        src={avatarUrl(avatar)}
        alt=""
        className={`block shrink-0 rounded-full ${className}`}
        onError={() => setFailed(avatar)}
      />
    )
  }
  return (
    <span
      aria-hidden
      className={`grid shrink-0 place-items-center rounded-full bg-primary font-semibold text-white ${className}`}
    >
      {initials(email) || <UserRound className="size-1/2" />}
    </span>
  )
}

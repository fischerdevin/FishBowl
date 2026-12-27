/** The profile pictures in public/avatars. The server accepts the same keys. */
export const avatars = [
  'aquarium-snail',
  'betta',
  'clownfish',
  'coral-branch',
  'diving-helmet',
  'mossy-rock',
  'pirate-ship',
  'scallop-shell',
  'seaweed',
  'treasure-chest',
]

export const avatarUrl = (avatar: string) => `/avatars/${avatar}.svg`

/** Turns "pirate-ship" into "Pirate ship". */
export const avatarName = (avatar: string) => avatar.charAt(0).toUpperCase() + avatar.slice(1).replaceAll('-', ' ')

/** Up to two letters from the part of the address before the @. */
export const initials = (email: string) =>
  email
    .split('@')[0]!
    .split(/[^a-z0-9]+/i)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('')

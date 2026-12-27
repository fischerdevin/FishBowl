import type { ReactElement } from 'react'

/** Types for FishbowlLogo.jsx. */
export default function FishbowlLogo(props: {
  className?: string
  /** Show just the bowl, without the wordmark. */
  iconOnly?: boolean
  /** Accessible name. Pass an empty string where the logo is decorative. */
  label?: string
}): ReactElement

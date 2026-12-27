const BOWL = 'M62 14h76c30 18 46 44 46 74 0 34-20 62-46 78H62c-26-16-46-44-46-78 0-30 16-56 46-74z'
const TOP = 34
const BOTTOM = 166

/** A fishbowl whose water level shows this month's spending as a share of last month's. */
export function Bowl({ level, label }: { level: number; label: string }) {
  const filled = Math.min(Math.max(level, 0), 1)
  const surface = BOTTOM - filled * (BOTTOM - TOP)
  const fishY = Math.min(surface + 34, BOTTOM - 22)

  return (
    <svg viewBox="0 0 200 180" role="img" aria-label={label} className="w-full">
      <clipPath id="bowl">
        <path d={BOWL} />
      </clipPath>
      <path d={BOWL} fill="var(--water-wash)" />
      <g clipPath="url(#bowl)">
        <g className="transition-transform duration-700 ease-out" style={{ transform: `translateY(${surface}px)` }}>
          <path d="M0 0q25-7 50 0t50 0 50 0 50 0v180H0z" fill="var(--water)" />
        </g>
        {filled > 0.25 && (
          <g className="transition-transform duration-700 ease-out" style={{ transform: `translate(100px, ${fishY}px)` }}>
            <path d="M-28 0c10-16 36-18 48-3l18-12v30L20 3C8 18-18 16-28 0z" fill="#ff8a4c" />
            <circle cx="-13" cy="-3" r="2.5" fill="#10292e" />
          </g>
        )}
      </g>
      <path d="M56 14h88" stroke="var(--previous)" strokeWidth="5" strokeLinecap="round" />
    </svg>
  )
}

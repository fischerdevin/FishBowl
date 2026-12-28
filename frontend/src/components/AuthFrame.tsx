import type { ReactNode } from 'react'
import FishbowlLogo from './FishbowlLogo'

/** The name and logo above the forms for people who aren't using the app yet. */
export function AuthFrame({ children }: { children: ReactNode }) {
  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-4 py-12">
      <div className="flex items-center gap-3">
        <FishbowlLogo iconOnly label="" className="-ml-1 block h-auto w-24 shrink-0" />
        {/* The logo has room above the bowl for the fish to jump, so the padding centers the name on the bowl. */}
        <h1 className="pt-4 text-4xl leading-none font-bold min-[22rem]:text-[2.5rem]">
          <span className="block">Fishbowl</span> <span className="block">Spending</span>
        </h1>
      </div>
      <p className="mt-4 text-muted">See clearly where your money goes.</p>
      {children}
    </main>
  )
}

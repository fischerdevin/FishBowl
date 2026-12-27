import type { LucideIcon } from 'lucide-react'
import { PageHeader } from '../components/PageHeader'

/** Holds the place of a feature that is in the navigation but not built yet. */
export function ComingSoonPage({
  title,
  description,
  icon: Icon,
}: {
  title: string
  description: string
  icon: LucideIcon
}) {
  return (
    <>
      <PageHeader title={title} description={description} />
      <section className="card flex flex-col items-center py-16 text-center">
        <span className="grid size-14 place-items-center rounded-full bg-card-aqua text-primary-hover">
          <Icon aria-hidden className="size-7" />
        </span>
        <h2 className="mt-4 text-section font-bold">Coming soon</h2>
        <p className="mt-1 text-muted">{title} aren't available yet.</p>
      </section>
    </>
  )
}

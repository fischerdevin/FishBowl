import { Cards } from '../components/Cards'
import { ChangePassword } from '../components/ChangePassword'
import { PageHeader } from '../components/PageHeader'
import { ProfilePicture } from '../components/ProfilePicture'
import type { User } from '../lib/api'

export function SettingsPage({ user }: { user: User }) {
  return (
    <>
      <PageHeader title="Settings" description="Your account and cards." addExpense={false} />
      <div className="space-y-4">
        <section className="card">
          <h2 className="text-section font-bold">Signed in as</h2>
          <p className="truncate text-muted">{user.email}</p>
        </section>
        <ProfilePicture user={user} />
        <Cards />
        <ChangePassword user={user} />
      </div>
    </>
  )
}

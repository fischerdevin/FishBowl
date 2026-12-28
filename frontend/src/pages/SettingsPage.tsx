import { useLocation } from 'react-router'
import { Cards } from '../components/Cards'
import { ChangePassword } from '../components/ChangePassword'
import { EmailAddress } from '../components/EmailAddress'
import { GoogleConnection } from '../components/GoogleConnection'
import { PageHeader } from '../components/PageHeader'
import { ProfilePicture } from '../components/ProfilePicture'
import { UsernameSetting } from '../components/UsernameSetting'
import type { User } from '../lib/api'
import { googleResult } from '../lib/google'

export function SettingsPage({ user }: { user: User }) {
  const google = googleResult(useLocation().search)
  return (
    <>
      <PageHeader title="Settings" description="Your account and cards." addExpense={false} />
      <div className="space-y-4">
        {google && (
          <p
            role={google.ok ? 'status' : 'alert'}
            className={`card font-semibold ${google.ok ? 'text-primary-hover' : 'text-danger'}`}
          >
            {google.message}
          </p>
        )}
        <EmailAddress user={user} />
        <UsernameSetting user={user} />
        <ProfilePicture user={user} />
        <Cards />
        <ChangePassword user={user} />
        <GoogleConnection user={user} />
      </div>
    </>
  )
}

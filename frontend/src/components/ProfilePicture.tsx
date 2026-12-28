import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useRef } from 'react'
import { api, type User } from '../lib/api'
import { displayName } from '../lib/username'
import { Avatar } from './Avatar'
import { AvatarPicker } from './AvatarPicker'

/** Shows the user's picture everywhere as soon as it's chosen, and puts the old one back if saving fails. */
export function ProfilePicture({ user }: { user: User }) {
  const queryClient = useQueryClient()
  const saved = useRef(user.avatar)
  const show = (update: (me: User) => User) =>
    queryClient.setQueryData<User | null>(['me'], (me) => (me ? update(me) : me))

  const save = useMutation({
    mutationFn: api.changeAvatar,
    // One at a time, so that the last choice is also the last one saved.
    scope: { id: 'avatar' },
    onSuccess: (_, avatar) => {
      saved.current = avatar
    },
    onError: (_, avatar) => show((me) => (me.avatar === avatar ? { ...me, avatar: saved.current } : me)),
  })

  function choose(avatar: string | null) {
    show((me) => ({ ...me, avatar }))
    save.mutate(avatar)
  }

  return (
    <section className="card">
      <h2 id="picture-title" className="text-section font-bold">
        Profile picture
      </h2>
      <div className="mt-4 flex flex-col gap-5 sm:flex-row sm:items-center">
        <Avatar name={displayName(user)} avatar={user.avatar} className="size-20 text-2xl" />
        <AvatarPicker labelledBy="picture-title" name={displayName(user)} value={user.avatar} onChange={choose} size="size-12" />
      </div>
      <p role="status" className="mt-3 min-h-5 text-sm font-semibold text-primary-hover">
        {save.isSuccess && 'Saved'}
      </p>
      {save.isError && (
        <p role="alert" className="text-sm text-danger">
          Your picture wasn't saved. Try again.
        </p>
      )}
    </section>
  )
}

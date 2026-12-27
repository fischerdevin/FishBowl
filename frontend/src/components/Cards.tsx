import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError, api, type Card, type CardInput } from '../lib/api'
import { MAX_CARD_NAME, cardProblems } from '../lib/cards'
import { Field } from './Field'
import { LoadError } from './LoadError'

const typeNames: Record<Card['type'], string> = { CREDIT: 'Credit', DEBIT: 'Debit' }

/** Card names appear on expenses too, so those are loaded again after a change. */
function useCardsChanged() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all(
      ['cards', 'transactions', 'dashboard'].map((key) => queryClient.invalidateQueries({ queryKey: [key] })),
    )
}

/** The user's cards, to add, edit and remove. */
export function Cards() {
  const cards = useQuery({ queryKey: ['cards'], queryFn: api.cards })
  const [editing, setEditing] = useState<number | null>(null)
  const [removing, setRemoving] = useState<Card | null>(null)
  const active = cards.data?.filter((card) => !card.removed) ?? []

  return (
    <section className="card">
      <h2 className="text-section font-bold">Cards</h2>
      <p className="mt-1 text-muted">
        Add the cards you use to track which one paid for what. Only a name is needed, so don't enter card numbers.
      </p>
      {cards.isError && <LoadError what="your cards" onRetry={() => cards.refetch()} />}
      {active.length > 0 && (
        <ul className="mt-4 divide-y divide-line border-y border-line">
          {active.map((card) => (
            <li key={card.id} className="py-3">
              {editing === card.id ? (
                <CardForm card={card} onDone={() => setEditing(null)} />
              ) : (
                <div className="flex items-center gap-2">
                  <div className="min-w-0 flex-1">
                    <p className="font-semibold wrap-break-word">{card.name}</p>
                    <p className="text-sm text-muted">{typeNames[card.type]}</p>
                  </div>
                  <button
                    type="button"
                    className="btn btn-quiet"
                    aria-label={`Edit ${card.name}`}
                    onClick={() => setEditing(card.id)}
                  >
                    Edit
                  </button>
                  <button
                    type="button"
                    className="btn text-danger hover:bg-danger/10"
                    aria-label={`Remove ${card.name}`}
                    onClick={() => setRemoving(card)}
                  >
                    Remove
                  </button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
      <div className="mt-4">
        <CardForm />
      </div>
      {removing && <RemoveCardDialog card={removing} onClose={() => setRemoving(null)} />}
    </section>
  )
}

/** Edits a card, or adds one when none is given. */
function CardForm({ card, onDone }: { card?: Card; onDone?: () => void }) {
  const cardsChanged = useCardsChanged()
  const [input, setInput] = useState<CardInput>({ name: card?.name ?? '', type: card?.type ?? 'CREDIT' })
  const [errors, setErrors] = useState<Record<string, string>>({})
  const save = useMutation({
    mutationFn: () => (card ? api.updateCard(card.id, input) : api.addCard(input)),
    onSuccess: async () => {
      await cardsChanged()
      if (!card) setInput((current) => ({ ...current, name: '' }))
      onDone?.()
    },
    onError: (error) => setErrors(error instanceof ApiError ? error.fields : {}),
  })

  function set(change: Partial<CardInput>) {
    setInput((current) => ({ ...current, ...change }))
    setErrors({})
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    const problems = cardProblems(input)
    setErrors(problems)
    save.reset()
    if (Object.keys(problems).length === 0) save.mutate()
  }

  return (
    <form noValidate onSubmit={submit} className="space-y-3">
      <div className="grid items-start gap-3 sm:grid-cols-[1fr_9rem]">
        <Field label="Card name" error={errors.name}>
          {(control) => (
            <input
              {...control}
              autoFocus={card !== undefined}
              autoComplete="off"
              placeholder="Chase Flex"
              maxLength={MAX_CARD_NAME}
              value={input.name}
              onChange={(e) => set({ name: e.target.value })}
            />
          )}
        </Field>
        <Field label="Type" error={errors.type}>
          {(control) => (
            <select
              {...control}
              disabled={card?.used}
              value={input.type}
              onChange={(e) => set({ type: e.target.value as Card['type'] })}
            >
              {Object.entries(typeNames).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          )}
        </Field>
      </div>
      {card?.used && (
        <p className="text-sm text-muted">The type can't change, because expenses already use this card.</p>
      )}
      {save.isError && Object.keys(errors).length === 0 && (
        <p role="alert" className="text-sm text-danger">
          That didn't go through. Try again.
        </p>
      )}
      <div className="flex gap-2">
        <button type="submit" className="btn btn-primary" disabled={save.isPending}>
          {card ? 'Save' : 'Add Card'}
        </button>
        {card && (
          <button type="button" className="btn btn-quiet" onClick={onDone}>
            Cancel
          </button>
        )}
      </div>
    </form>
  )
}

function RemoveCardDialog({ card, onClose }: { card: Card; onClose: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null)
  const cardsChanged = useCardsChanged()
  useEffect(() => dialog.current?.showModal(), [])
  const remove = useMutation({
    mutationFn: () => api.removeCard(card.id),
    onSuccess: async () => {
      await cardsChanged()
      onClose()
    },
  })

  return (
    <dialog
      ref={dialog}
      onClose={onClose}
      aria-labelledby="remove-card-title"
      className="m-auto w-full max-w-md rounded-2xl bg-surface p-5 text-ink backdrop:bg-black/50 sm:p-6"
    >
      <h2 id="remove-card-title" className="text-section font-bold wrap-break-word">
        Remove {card.name}?
      </h2>
      <p className="mt-2 text-muted">
        You won't be able to choose it for new expenses. Past expenses keep its name, and adding the same name again
        brings it back.
      </p>
      {remove.isError && (
        <p role="alert" className="mt-3 text-sm text-danger">
          The card wasn't removed. Try again.
        </p>
      )}
      <div className="mt-5 flex justify-end gap-2">
        <button type="button" className="btn btn-quiet" onClick={onClose}>
          Cancel
        </button>
        <button
          type="button"
          className="btn bg-danger text-white"
          disabled={remove.isPending}
          onClick={() => remove.mutate()}
        >
          Remove Card
        </button>
      </div>
    </dialog>
  )
}

import { useState, type ComponentProps } from 'react'

/** A password field with a button that shows what was typed. It starts hidden. */
export function PasswordInput({ className = '', ...input }: Omit<ComponentProps<'input'>, 'type'>) {
  const [shown, setShown] = useState(false)
  return (
    <div className="relative">
      <input
        {...input}
        type={shown ? 'text' : 'password'}
        autoCapitalize="none"
        autoCorrect="off"
        // Some browsers send visible text away to check its spelling.
        spellCheck={false}
        className={`${className} pr-16`}
      />
      <button
        type="button"
        aria-label={shown ? 'Hide password' : 'Show password'}
        aria-controls={input.id}
        className="absolute inset-y-0 right-0 rounded-lg px-3 text-sm font-semibold text-primary-hover hover:underline"
        onClick={() => setShown(!shown)}
      >
        {shown ? 'Hide' : 'Show'}
      </button>
    </div>
  )
}

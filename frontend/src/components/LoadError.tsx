export function LoadError({ what, onRetry }: { what: string; onRetry: () => void }) {
  return (
    <div className="card" role="alert">
      <p className="font-semibold">Couldn't load {what}.</p>
      <p className="mt-1 text-muted">Check that the server is running, then try again.</p>
      <button type="button" className="btn btn-primary mt-4" onClick={onRetry}>
        Try again
      </button>
    </div>
  )
}

# Receipts, paused on 2026-12-27

Paused halfway to work on budgets. Nothing here is built, run or shipped with the app.

## What exists

Backend only, in `new-files/`, plus `existing-files.patch` for edits to files that were already there.
It compiled, but it has never been run or tested.

- A `receipts` table, and `transactions.receipt_id`
- Upload, list, view, image, confirm and delete endpoints under `/api/receipts`
- `ReceiptReader`, the interface any reader has to implement. `ReceiptService` checks every reader's
  answer and drops values that a transaction wouldn't accept.
- `ClaudeReceiptReader`, which uses Claude's API. It is switched off by default and was never called.

## Undecided: the reader

A free model running on the Mac, such as Qwen3-VL through Ollama, is being considered instead of
Claude's API. If that is chosen, write another `ReceiptReader` and drop `ClaudeReceiptReader`, the
`anthropic-java` dependency and the `receipts.claude` settings. The rest doesn't depend on the reader.

## What is missing

- All backend tests
- The whole frontend: upload, photo capture, shrinking large photos, the review screen and the list.
  The review screen should share the expense form in `TransactionDialog.tsx`.
- Trying a reader on real receipts

## Putting it back

From the repository root:

```sh
cp -R paused/receipts/new-files/ .
git apply paused/receipts/existing-files.patch
```

Then rename `V2__receipts.sql` to the next free migration number, because later features took V2 onward. If the patch
no longer applies cleanly, use `git apply --reject` and finish by hand.

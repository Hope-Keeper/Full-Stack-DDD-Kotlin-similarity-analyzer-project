import { bookInputSchema, currentSuggestion, type BookInput, type Decision, type Snapshot, type Activity } from './model'
import { BkTree, score, THRESHOLD } from './matching'

export class WorkspaceError extends Error {
  constructor(message: string, public status = 400) { super(message) }
}
const id = () => crypto.randomUUID()
export function event(state: Snapshot, kind: Activity['kind'], title: string, detail: string) {
  state.events.unshift({ id: id(), kind, title, detail, at: new Date().toISOString() })
  state.events = state.events.slice(0, 200)
}
export const clone = (s: Snapshot): Snapshot => structuredClone(s)
export function analyze(state: Snapshot): Snapshot {
  const next = clone(state), books = next.books.filter(b => !b.deleted).sort((a, b) => a.id.localeCompare(b.id))
  if (books.length > 1000) throw new WorkspaceError('This workspace supports analysis of up to 1,000 active books.', 409)
  const index = new BkTree(books)
  let compared = 0, created = 0
  for (const a of books) for (const b of index.candidates(a).filter(b => b.id > a.id)) {
    compared++
    const confidence = score(a, b)
    if (confidence < THRESHOLD || next.suggestions.some(s => s.firstBookId === a.id && s.secondBookId === b.id && s.firstRevision === a.revision && s.secondRevision === b.revision)) continue
    next.suggestions.push({
      id: id(), firstBookId: a.id, secondBookId: b.id, firstRevision: a.revision, secondRevision: b.revision,
      score: confidence, status: 'PENDING', reviews: [], stale: false, createdAt: new Date().toISOString(),
    })
    created++
  }
  next.analysis = { books: books.length, compared, created }
  next.suggestions = next.suggestions.map(s => currentSuggestion(s, next.books))
  event(next, 'analysis', 'Catalog analysis completed', `${compared} candidate pairs checked · ${created} new suggestions`)
  return next
}
export function saveBook(state: Snapshot, input: BookInput, bookId?: string, revision?: number): Snapshot {
  const parsed = bookInputSchema.safeParse(input)
  if (!parsed.success) throw new WorkspaceError(parsed.error.issues[0].message)
  const next = clone(state), now = new Date().toISOString()
  if (bookId) {
    const book = next.books.find(b => b.id === bookId && !b.deleted)
    if (!book) throw new WorkspaceError('This book is no longer available.', 404)
    if (book.revision !== revision) throw new WorkspaceError('This book changed. Refresh before editing.', 409)
    Object.assign(book, parsed.data, { revision: book.revision + 1, updatedAt: now })
  } else next.books.push({ ...parsed.data, id: id(), revision: 0, createdAt: now, updatedAt: now })
  next.suggestions = next.suggestions.map(s => currentSuggestion(s, next.books))
  event(next, 'book', bookId ? 'Book updated' : 'Book added', input.title)
  return next
}
export function deleteBook(state: Snapshot, bookId: string, revision: number): Snapshot {
  const next = clone(state), book = next.books.find(b => b.id === bookId && !b.deleted)
  if (!book) throw new WorkspaceError('This book is no longer available.', 404)
  if (book.revision !== revision) throw new WorkspaceError('This book changed. Refresh before deleting.', 409)
  book.deleted = true; book.revision++; book.updatedAt = new Date().toISOString()
  next.suggestions = next.suggestions.map(s => currentSuggestion(s, next.books))
  event(next, 'delete', 'Book removed from catalog', book.title)
  return next
}
export function vote(state: Snapshot, suggestionId: string, reviewerId: string, decision: Decision): Snapshot {
  const next = clone(state), s = next.suggestions.find(s => s.id === suggestionId)
  if (!s) throw new WorkspaceError('Suggestion not found.', 404)
  if (currentSuggestion(s, next.books).stale) throw new WorkspaceError('The records changed. Run analysis for a fresh suggestion.', 409)
  if (s.status !== 'PENDING') throw new WorkspaceError('This decision is final.', 409)
  if (s.reviews.some(r => r.reviewerId === reviewerId)) throw new WorkspaceError('You have already reviewed this pair.', 409)
  s.reviews.push({ reviewerId, decision, createdAt: new Date().toISOString() })
  if (s.reviews.filter(r => r.decision === 'APPROVE').length >= 2) s.status = 'DUPLICATE'
  if (s.reviews.filter(r => r.decision === 'REJECT').length >= 2) s.status = 'NOT_DUPLICATE'
  event(next, 'review', decision === 'APPROVE' ? 'Duplicate vote recorded' : 'Not-duplicate vote recorded',
    `${reviewerId.replace('demo:', '')} reviewed a pair · ${s.status === 'PENDING' ? 'awaiting another reviewer' : 'decision finalized'}`)
  return next
}

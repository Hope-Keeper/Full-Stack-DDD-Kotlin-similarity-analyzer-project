import { z } from 'zod'

export const bookInputSchema = z.object({
  title: z.string().trim().min(1, 'Give this book a title.').max(200),
  author: z.string().trim().min(1, 'An author is required.').max(200),
  publicationYear: z.number().int().min(1).max(9999).nullable().default(null),
  isbn: z.string().regex(/^[0-9Xx -]{10,20}$/, 'ISBN must be 10–20 characters: digits, X, spaces or hyphens.').nullable().default(null),
})
export const bookSchema = bookInputSchema.extend({
  id: z.string(), revision: z.number().int().nonnegative(),
  createdAt: z.string(), updatedAt: z.string(), deleted: z.boolean().optional(),
})
export const reviewSchema = z.object({ reviewerId: z.string(), decision: z.enum(['APPROVE', 'REJECT']), createdAt: z.string() })
export const suggestionSchema = z.object({
  id: z.string(), firstBookId: z.string(), secondBookId: z.string(),
  firstRevision: z.number(), secondRevision: z.number(), score: z.number().min(0).max(1),
  status: z.enum(['PENDING', 'DUPLICATE', 'NOT_DUPLICATE']),
  reviews: z.array(reviewSchema), stale: z.boolean(), createdAt: z.string(),
})
export const eventSchema = z.object({
  id: z.string(), title: z.string(), detail: z.string(), at: z.string(),
  kind: z.enum(['book', 'analysis', 'review', 'delete']),
})
export const analysisSchema = z.object({ books: z.number(), compared: z.number(), created: z.number() })
export const snapshotSchema = z.object({
  version: z.literal(1), books: z.array(bookSchema), suggestions: z.array(suggestionSchema),
  events: z.array(eventSchema), analysis: analysisSchema.nullable(),
})
export type BookInput = z.infer<typeof bookInputSchema>
export type Book = z.infer<typeof bookSchema>
export type Suggestion = z.infer<typeof suggestionSchema>
export type Decision = 'APPROVE' | 'REJECT'
export type Activity = z.infer<typeof eventSchema>
export type Analysis = z.infer<typeof analysisSchema>
export type Snapshot = z.infer<typeof snapshotSchema>
export type Mode = 'demo' | 'live'
export const personas = [
  { id: 'alex', name: 'Alex Morgan', initials: 'AM', role: 'Catalog editor', color: '#e7b995' },
  { id: 'mira', name: 'Mira Chen', initials: 'MC', role: 'Book reviewer', color: '#abc8b4' },
  { id: 'jonah', name: 'Jonah Reed', initials: 'JR', role: 'Book reviewer', color: '#bdb6d2' },
]
export const reviewerName = (id: string) => personas.find(p => id === p.id || id === 'demo:' + p.id)?.name ?? id
export const currentSuggestion = (s: Suggestion, books: Book[]): Suggestion => {
  const a = books.find(b => b.id === s.firstBookId)
  const b = books.find(b => b.id === s.secondBookId)
  return { ...s, stale: !a || !b || !!a.deleted || !!b.deleted || a.revision !== s.firstRevision || b.revision !== s.secondRevision }
}
export const visibleBooks = (s: Snapshot) => s.books.filter(b => !b.deleted)
export const statusLabel = (s: Suggestion) => s.stale ? 'Outdated' : ({
  PENDING: 'Needs review', DUPLICATE: 'Confirmed', NOT_DUPLICATE: 'Not a duplicate',
}[s.status])

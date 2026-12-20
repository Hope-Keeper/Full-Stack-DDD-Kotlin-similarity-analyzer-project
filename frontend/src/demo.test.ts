import { describe, expect, it } from 'vitest'
import { analyze, saveBook, vote, deleteBook } from './demo'
import { makeSeed } from './seed'
import { BkTree, distance, normalize, score, THRESHOLD } from './matching'
import { type Book, type Snapshot } from './model'

describe('catalog and review workflow', () => {
  const blank = (): Snapshot => ({ version: 1, books: [], suggestions: [], events: [], analysis: null })
  it('adds records, analyzes idempotently, and needs two independent votes', () => {
    let state = saveBook(blank(), { title: 'The Paper Garden', author: 'Mira Vale', publicationYear: null, isbn: null })
    state = saveBook(state, { title: 'The Paper Gardn', author: 'Mira Vale', publicationYear: null, isbn: null })
    state = analyze(state)
    expect(state.suggestions).toHaveLength(1)
    expect(analyze(state).analysis?.created).toBe(0)
    const suggestion = state.suggestions[0]
    state = vote(state, suggestion.id, 'alex', 'APPROVE')
    expect(state.suggestions[0].status).toBe('PENDING')
    expect(() => vote(state, suggestion.id, 'alex', 'REJECT')).toThrow('already')
    state = vote(state, suggestion.id, 'mira', 'APPROVE')
    expect(state.suggestions[0].status).toBe('DUPLICATE')
    expect(state.books).toHaveLength(2)
    expect(() => vote(state, suggestion.id, 'jonah', 'APPROVE')).toThrow('final')
  })
  it('allows a third reviewer to settle a split vote', () => {
    let state = makeSeed()
    const split = state.suggestions.find(s => s.status === 'PENDING' && s.reviews.length === 2)!
    state = vote(state, split.id, 'alex', 'REJECT')
    expect(state.suggestions.find(s => s.id === split.id)?.status).toBe('NOT_DUPLICATE')
  })
  it('invalidates historical decisions on edit or deletion, and detects revision conflicts', () => {
    let state = makeSeed(), pair = state.suggestions.find(s => s.status === 'DUPLICATE')!
    const book = state.books.find(b => b.id === pair.firstBookId)!
    expect(() => saveBook(state, book, book.id, 99)).toThrow('changed')
    state = saveBook(state, { ...book, title: book.title + '!' }, book.id, 0)
    expect(state.suggestions.find(s => s.id === pair.id)?.stale).toBe(true)
    expect(() => vote(state, pair.id, 'alex', 'APPROVE')).toThrow('changed')
    state = analyze(state)
    expect(state.suggestions.filter(s => s.firstBookId === pair.firstBookId)).toHaveLength(2)
    expect(() => deleteBook(state, book.id, 0)).toThrow('changed')
    state = deleteBook(state, book.id, 1)
    expect(state.books.find(b => b.id === book.id)?.deleted).toBe(true)
    expect(state.suggestions.filter(s => s.firstBookId === book.id).every(s => s.stale)).toBe(true)
  })
  it('rejects invalid input without changing the original state', () => {
    const state = makeSeed()
    expect(() => saveBook(state, { title: ' ', author: 'X', publicationYear: null, isbn: null })).toThrow()
    expect(state.books).toHaveLength(18)
  })
})

describe('BK-tree and Unicode Levenshtein', () => {
  it('uses Unicode code points, normalization, and actual edit distance', () => {
    expect(distance('kitten', 'sitting')).toBe(3)
    expect(distance('😀a', '😀b')).toBe(1)
    expect(normalize('  CAFÉ—Orchard! ')).toBe('cafe orchard')
    expect(normalize('كتاب ي')).toBe('کتاب ی')
  })
  it('returns exactly the same final matches as exhaustive search', () => {
    const books: Book[] = Array.from({ length: 100 }, (_, i) => ({
      id: String(i), title: 'abc'.repeat(i % 17 + 1) + (i % 3 ? ' garden' : ' orchard'),
      author: i % 2 ? 'Mira Vale' : 'Rowan Finch', publicationYear: null, isbn: null, revision: 0, createdAt: '', updatedAt: '',
    }))
    books.push({ ...books[0], id: 'emoji', title: '😀 garden' })
    const tree = new BkTree(books)
    for (const a of books) {
      const all = books.filter(b => b.id !== a.id && score(a, b) >= THRESHOLD).map(b => b.id).sort()
      const pruned = tree.candidates(a).filter(b => score(a, b) >= THRESHOLD).map(b => b.id).sort()
      expect(pruned).toEqual(all)
    }
  })
})

import type { Snapshot, Book } from './model'
import { analyze, vote } from './demo'

const catalog = [
  ['The Clockwork Orchard', 'Mira Vale', 2022],
  ['The Clockwork Orchrd', 'Mira Vale', 2022],
  ['Maps of the Quiet Sea', 'Rowan Finch', 2021],
  ['Maps of the Quiet Sea!', 'Rowan Finch', 2021],
  ['The Art of Slow Living', 'Elena Brooks', 2023],
  ['The Art of Slow Livng', 'Elena Brooks', 2023],
  ['Letters from the Moon', 'Oliver Hart', 2020],
  ['Letters From The Moon', 'Oliver Hart', 2020],
  ['A Pocket Guide to Cloud Gardens', 'Tessa Brook', 2023],
  ['The Last Bookshop on Willow Lane', 'Clara West', 2024],
  ['The Last Bookshop on Willow Ln', 'Clara West', 2024],
  ['Beneath the Paper Sky', 'Noah Ellis', 2019],
  ['Beneath the Paper Skies', 'Noah Ellis', 2020],
  ['An Atlas of Small Wonders', 'Ada Mercer', 2024],
  ['Wildwood & Other Stories', 'Luca Reed', 2021],
  ['Wildwood and Other Stories', 'Luca Reed', 2021],
  ['The Geometry of Home', 'Iris Bell', 2022],
  ['Where the River Remembers', 'Samuel Ash', 2023],
] as const
export function makeSeed(): Snapshot {
  const now = new Date().toISOString()
  const books: Book[] = catalog.map(([title, author, publicationYear], i) => ({
    id: `seed-${String(i + 1).padStart(2, '0')}`, title, author, publicationYear, isbn: null,
    revision: 0, createdAt: now, updatedAt: now,
  }))
  let state = analyze({ version: 1, books, suggestions: [], events: [], analysis: null })
  const find = (id: string) => state.suggestions.find(s => s.firstBookId === id)!
  for (const reviewer of ['mira', 'jonah']) state = vote(state, find('seed-03').id, reviewer, 'APPROVE')
  for (const reviewer of ['mira', 'jonah']) state = vote(state, find('seed-12').id, reviewer, 'REJECT')
  state = vote(state, find('seed-05').id, 'mira', 'APPROVE')
  state = vote(state, find('seed-05').id, 'jonah', 'REJECT')
  state = vote(state, find('seed-01').id, 'mira', 'APPROVE')
  return state
}

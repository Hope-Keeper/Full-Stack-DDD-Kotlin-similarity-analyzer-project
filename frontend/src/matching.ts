import type { Book } from './model'

export const THRESHOLD = 0.85
export const normalize = (value: string) => value.normalize('NFKD').replace(/\p{M}+/gu, '')
  .toLowerCase().replace(/ي/g, 'ی').replace(/ك/g, 'ک').replace(/[^\p{L}\p{N}]+/gu, ' ').trim()

export function distance(left: string, right: string) {
  const a = [...left], b = [...right]
  let previous = Array.from({ length: b.length + 1 }, (_, i) => i)
  for (let i = 0; i < a.length; i++) {
    const next = [i + 1]
    for (let j = 0; j < b.length; j++) {
      next[j + 1] = Math.min(next[j] + 1, previous[j + 1] + 1, previous[j] + (a[i] === b[j] ? 0 : 1))
    }
    previous = next
  }
  return previous[b.length]
}

export function similarity(left: string, right: string) {
  const a = normalize(left), b = normalize(right)
  if (!a || !b) return 0
  return 1 - distance(a, b) / Math.max([...a].length, [...b].length)
}
export function score(a: Pick<Book, 'title' | 'author'>, b: Pick<Book, 'title' | 'author'>) {
  return (similarity(a.title, b.title) + similarity(a.author, b.author)) / 2
}

type Node = { title: string; books: Book[]; children: Map<number, Node> }

export class BkTree {
  private root?: Node
  private maxLength = 0
  constructor(books: Book[]) {
    for (const book of books) {
      const title = normalize(book.title)
      this.maxLength = Math.max(this.maxLength, [...title].length)
      if (!this.root) { this.root = { title, books: [book], children: new Map() }; continue }
      let node = this.root
      while (true) {
        const d = distance(title, node.title)
        if (d === 0) { node.books.push(book); break }
        const child = node.children.get(d)
        if (child) node = child
        else { node.children.set(d, { title, books: [book], children: new Map() }); break }
      }
    }
  }
  candidates(book: Book) {
    const title = normalize(book.title)
    const radius = Math.ceil((1 - (2 * THRESHOLD - 1)) * Math.max([...title].length, this.maxLength))
    const stack = this.root ? [this.root] : [], found: Book[] = []
    while (stack.length) {
      const node = stack.pop()!, d = distance(title, node.title)
      if (d <= radius) found.push(...node.books.filter(b => b.id !== book.id))
      for (const [edge, child] of node.children) if (edge >= d - radius && edge <= d + radius) stack.push(child)
    }
    return found.sort((a, b) => a.id.localeCompare(b.id))
  }
}

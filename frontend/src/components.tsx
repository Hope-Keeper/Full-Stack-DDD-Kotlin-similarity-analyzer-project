import { useEffect, useRef, type ReactNode } from 'react'
import { ArrowRight, BookOpen, Check, ChevronLeft, ChevronRight, X } from 'lucide-react'
import { type Book, type Suggestion, statusLabel } from './model'

export const date = (value: string) => new Intl.DateTimeFormat('en', { month: 'short', day: 'numeric', year: 'numeric' }).format(new Date(value))
export const time = (value: string) => new Intl.DateTimeFormat('en', { hour: 'numeric', minute: '2-digit' }).format(new Date(value))
export const percent = (value: number) => Math.round(value * 100) + '%'
const colors = [
  ['#d4ab83', '#443b32'], ['#bccbb8', '#294a3d'], ['#a8becb', '#243c4a'],
  ['#c6b9d1', '#44394f'], ['#d9c786', '#575031'], ['#d4b1ab', '#613e39'],
]
export function Cover({ book, large = false }: { book?: Pick<Book, 'title' | 'author'>; large?: boolean }) {
  const n = [...(book?.author ?? '')].reduce((a, c) => a + c.charCodeAt(0), 0) % colors.length
  return <div className={'cover ' + (large ? 'large' : '')} style={{ backgroundColor: colors[n][0], color: colors[n][1] }} aria-hidden="true">
    <span className="cover-ornament">F</span>{large && <><span className="cover-title">{book?.title}</span><span className="cover-author">{book?.author}</span></>}
    <span className="cover-rule" />
  </div>
}
export function Status({ suggestion }: { suggestion: Suggestion }) {
  return <span className={'badge ' + (suggestion.stale ? 'outdated' : suggestion.status.toLowerCase())}><i />{statusLabel(suggestion)}</span>
}
export function Confidence({ value }: { value: number }) {
  return <span className="confidence"><span className="score-track"><i style={{ width: percent(value) }} /></span><strong>{percent(value)}</strong></span>
}
export function Empty({ title, children, action }: { title: string; children: ReactNode; action?: ReactNode }) {
  return <div className="empty"><span className="empty-icon"><BookOpen size={28}/></span><h3>{title}</h3><p>{children}</p>{action}</div>
}
export function Modal({ title, eyebrow, children, onClose, wide = false }: { title: string; eyebrow?: string; children: ReactNode; onClose: () => void; wide?: boolean }) {
  const dialog = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const element = dialog.current!
    element.showModal()
    return () => element.close()
  }, [])
  return <dialog ref={dialog} className={'modal ' + (wide ? 'wide' : '')} aria-labelledby="modal-title"
    onCancel={e => { e.preventDefault(); onClose() }} onClick={e => { if (e.target === dialog.current) onClose() }}>
    <header className="modal-header"><div>{eyebrow && <span className="eyebrow">{eyebrow}</span>}<h2 id="modal-title">{title}</h2></div><button className="icon-button" aria-label="Close dialog" onClick={onClose}><X size={20}/></button></header>
    {children}
  </dialog>
}
export function Pagination({ page, total, size, setPage }: { page: number; total: number; size: number; setPage: (p: number) => void }) {
  const pages = Math.max(1, Math.ceil(total / size))
  return <div className="pagination"><span>{total ? `${page * size + 1}–${Math.min((page + 1) * size, total)} of ${total} records` : '0 records'}</span>
    <div><button className="icon-button" aria-label="Previous page" disabled={page <= 0} onClick={() => setPage(page - 1)}><ChevronLeft size={17}/></button>
    <span>Page {page + 1} of {pages}</span><button className="icon-button" aria-label="Next page" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}><ChevronRight size={17}/></button></div></div>
}
export function PairTitle({ suggestion, books, onOpen }: { suggestion: Suggestion; books: Book[]; onOpen: () => void }) {
  const a = books.find(b => b.id === suggestion.firstBookId), b = books.find(b => b.id === suggestion.secondBookId)
  return <button className="pair-title" onClick={onOpen}><div className="pair-covers"><Cover book={a}/><Cover book={b}/></div>
    <span><strong>{a?.title ?? 'Unavailable record'}</strong><span>{b?.title ?? 'Unavailable record'}</span></span></button>
}
export function CheckList({ items }: { items: string[] }) {
  return <ul className="check-list">{items.map(item => <li key={item}><Check size={16}/>{item}</li>)}</ul>
}
export function TextLink({ children, onClick }: { children: ReactNode; onClick: () => void }) {
  return <button className="text-link" onClick={onClick}>{children}<ArrowRight size={16}/></button>
}

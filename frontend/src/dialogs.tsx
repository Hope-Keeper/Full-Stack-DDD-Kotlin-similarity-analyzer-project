import { useState, type FormEvent } from 'react'
import { ArrowRight, ArrowUpRight, Check, CheckCheck, CircleAlert, Database, Download, FileJson, GitCompareArrows, LockKeyhole, Pencil, RefreshCw, ShieldCheck, Trash2, Upload, X } from 'lucide-react'
import { z } from 'zod'
import { type Book, type BookInput, type Suggestion, type Decision, bookInputSchema, personas, reviewerName } from './model'
import { Workspace } from './workspace'
import { Cover, Modal, Status, date, percent, Empty } from './components'
import { distance, normalize, similarity } from './matching'
import type { Run } from './App'

export function BookEditor({ book, busy, close, save }: {
  book?: Book; busy: boolean; close: () => void; save: (input: BookInput, id?: string, revision?: number) => Promise<void>
}) {
  const [title, setTitle] = useState(book?.title ?? '')
  const [author, setAuthor] = useState(book?.author ?? '')
  const [year, setYear] = useState(book?.publicationYear?.toString() ?? '')
  const [isbn, setIsbn] = useState(book?.isbn ?? '')
  const [revision] = useState(book?.revision)
  const [error, setError] = useState('')
  const submit = (e: FormEvent) => {
    e.preventDefault()
    const result = bookInputSchema.safeParse({ title, author, publicationYear: year ? Number(year) : null, isbn: isbn.trim() || null })
    if (!result.success) { setError(result.error.issues[0].message); return }
    setError(''); save(result.data, book?.id, revision)
  }
  return <Modal title={book ? 'A little care for this record.' : 'Make room for another story.'} eyebrow={book ? 'EDIT BOOK' : 'ADD TO YOUR CATALOG'} onClose={close}>
    <form onSubmit={submit} className="modal-body form">
      <label>Book title <span>*</span><input autoFocus required maxLength={200} value={title} onChange={e => setTitle(e.target.value)} placeholder="e.g. The Clockwork Orchard"/></label>
      <label>Author <span>*</span><input required maxLength={200} value={author} onChange={e => setAuthor(e.target.value)} placeholder="e.g. Mira Vale"/></label>
      <div className="form-grid"><label>Publication year<small>Optional</small><input type="number" min={1} max={9999} value={year} onChange={e => setYear(e.target.value)} placeholder="2024"/></label><label>ISBN<small>Optional</small><input maxLength={20} value={isbn} onChange={e => setIsbn(e.target.value)} placeholder="978-1-23456-789-0"/></label></div>
      <div className="notice"><ShieldCheck size={18}/><span>{book ? 'Saving creates a new revision. Previous matching decisions become outdated; run analysis again to review this version.' : 'Your original record is always preserved. Analysis creates suggestions, never automatic merges.'}</span></div>
      {error && <p className="form-error" role="alert">{error}</p>}
      <div className="modal-actions"><button type="button" className="secondary" onClick={close}>Cancel</button><button className="primary" disabled={busy}>{busy ? 'Saving…' : book ? 'Save changes' : 'Add book'}<ArrowRight size={16}/></button></div>
    </form>
  </Modal>
}
export function BookDetails({ book, suggestions, books, canEdit, busy, close, edit, compare, remove }: {
  book?: Book; suggestions: Suggestion[]; books: Book[]; canEdit: boolean; busy: boolean; close: () => void; edit: (b: Book) => void; compare: (s: Suggestion) => void; remove: (b: Book) => Promise<void>
}) {
  const [confirmDelete, setConfirmDelete] = useState(false)
  if (!book) return <Modal title="This record is no longer available." onClose={close}><Empty title="The catalog changed">Another editor may have removed this book. Close this panel to see the latest catalog.</Empty></Modal>
  const related = suggestions.filter(s => [s.firstBookId, s.secondBookId].includes(book.id))
  return <Modal title="Between the covers." eyebrow="BOOK DETAILS" onClose={close} wide>
    <div className="modal-body"><div className="book-detail-hero"><Cover book={book} large/><div><span className="eyebrow">CATALOG RECORD · REVISION {book.revision}</span><h2>{book.title}</h2><p>by {book.author}</p><div className="book-metadata"><div><small>PUBLISHED</small><strong>{book.publicationYear ?? 'Not provided'}</strong></div><div><small>ISBN</small><strong>{book.isbn ?? 'Not provided'}</strong></div></div><small className="subtle">Added {date(book.createdAt)} · Updated {date(book.updatedAt)}</small></div></div>
      <div className="detail-section"><h3>Connections & suggestions <span className="count-pill">{related.length}</span></h3>{related.length ? related.map(s => {
        const other = books.find(b => b.id === (s.firstBookId === book.id ? s.secondBookId : s.firstBookId))
        return <button className="related-pair" key={s.id} onClick={() => compare(s)}><Cover book={other}/><span><strong>{other?.title ?? 'Unavailable record'}</strong><small>{percent(s.score)} similarity</small></span><Status suggestion={s}/><ArrowUpRight size={16}/></button>
      }) : <p className="subtle">No suggestions yet. Run an analysis to look for similar records.</p>}</div>
      <details className="record-identifiers"><summary>Record identifiers</summary><code>{book.id}</code></details>
      {confirmDelete ? <div className="notice warning delete-confirm"><CircleAlert size={20}/><div><strong>Remove “{book.title}”?</strong><p>This removes it from the active catalog. Related suggestions remain as outdated history. This action cannot be undone from the interface.</p><div className="actions"><button className="danger" disabled={busy} onClick={() => remove(book)}>Yes, remove book</button><button className="secondary" onClick={() => setConfirmDelete(false)}>Keep book</button></div></div></div> : <div className="modal-actions spread"><button className="danger-text" disabled={!canEdit || busy} onClick={() => setConfirmDelete(true)}><Trash2 size={16}/>Remove book</button><button className="primary" disabled={!canEdit || busy} onClick={() => edit(book)}><Pencil size={16}/>Edit record</button></div>}
    </div>
  </Modal>
}
export function CompareDialog({ suggestion: s, books, subject, canVote, busy, close, vote, persona, changePersona, canSwitch }: {
  suggestion?: Suggestion; books: Book[]; subject: string; canVote: boolean; busy: boolean; close: () => void; vote: (d: Decision) => Promise<boolean>; persona: string; changePersona: (id: string) => Promise<void>; canSwitch: boolean
}) {
  const [explain, setExplain] = useState(false)
  if (!s) return <Modal title="Suggestion unavailable" onClose={close}><Empty title="The workspace changed">Refresh the queue and choose another suggestion.</Empty></Modal>
  const a = books.find(b => b.id === s.firstBookId), b = books.find(b => b.id === s.secondBookId)
  const voted = s.reviews.some(r => r.reviewerId === subject)
  const locked = s.stale || s.status !== 'PENDING' || voted || !canVote
  const titleScore = a && b ? similarity(a.title, b.title) : 0
  const authorScore = a && b ? similarity(a.author, b.author) : 0
  const approves = s.reviews.filter(r => r.decision === 'APPROVE').length
  const rejects = s.reviews.filter(r => r.decision === 'REJECT').length
  return <Modal title="Two records. One story?" eyebrow="COMPARE & REVIEW" onClose={close} wide>
    <div className="modal-body comparison"><div className="compare-summary"><Status suggestion={s}/><span><strong>{percent(s.score)}</strong> similarity at analysis</span></div>
      {s.stale && <div className="notice warning"><CircleAlert size={19}/><span>One or both books changed or were removed. These are the current records, not the original evaluated versions. Run analysis to create a fresh suggestion.</span></div>}
      <div className="compare-grid">{[a, b].map((book, i) => <article key={i} className="compare-book"><div className="compare-book-top"><span className="eyebrow">RECORD {i ? 'B' : 'A'}</span><small>Evaluated v{i ? s.secondRevision : s.firstRevision}{book ? ' · current v' + book.revision : ''}</small></div>
        <div className="compare-book-heading"><Cover book={book}/><h3>{book?.title ?? 'Record no longer available'}</h3></div>
        <dl><div><dt>Author</dt><dd>{book?.author ?? '—'}</dd></div><div><dt>Published</dt><dd>{book?.publicationYear ?? 'Not provided'}</dd></div><div><dt>ISBN</dt><dd>{book?.isbn ?? 'Not provided'}</dd></div><div><dt>Catalog ID</dt><dd><code>{book?.id ?? (i ? s.secondBookId : s.firstBookId)}</code></dd></div></dl></article>)}</div>
      {!s.stale && a && b && <div className="match-explanation"><button onClick={() => setExplain(!explain)} aria-expanded={explain}><GitCompareArrows size={17}/><strong>Why were these paired?</strong><span>Title {percent(titleScore)} · Author {percent(authorScore)}</span><span>{explain ? '−' : '+'}</span></button>{explain && <div className="explanation-body"><p>Each field has equal weight. The average of title and author similarity is {percent((titleScore + authorScore) / 2)}, above the 85% review threshold.</p><div><code>{normalize(a.title)}</code><span>↔</span><code>{normalize(b.title)}</code></div><p>Title edit distance: <strong>{distance(normalize(a.title), normalize(b.title))}</strong>. Case, punctuation and accents are normalized before comparison. Publication year and ISBN are shown for your judgment but do not affect the score.</p></div>}</div>}
      <section className="review-section"><div className="section-heading compact"><div><h3>Two voices make it official.</h3><p>{approves} duplicate {approves === 1 ? 'vote' : 'votes'} · {rejects} not-duplicate {rejects === 1 ? 'vote' : 'votes'}</p></div><span className="review-count">{s.reviews.length} {s.reviews.length === 1 ? 'review' : 'reviews'}</span></div>
        {s.reviews.length ? <div className="review-history">{s.reviews.map(r => <div key={r.reviewerId}><span className={'review-symbol ' + (r.decision === 'APPROVE' ? '' : 'rejected')}>{r.decision === 'APPROVE' ? <Check size={16}/> : <X size={16}/>}</span><span><strong>{reviewerName(r.reviewerId)}</strong><small>{date(r.createdAt)}</small></span><span>{r.decision === 'APPROVE' ? 'Duplicate' : 'Not a duplicate'}</span></div>)}</div> : <p className="no-reviews">Be the first to give this pair a closer look.</p>}
        {s.status === 'PENDING' && approves === 1 && rejects === 1 && !s.stale && <div className="notice"><GitCompareArrows size={18}/><span>The reviewers disagree. A third reviewer can make the deciding vote.</span></div>}
      </section>
      {canSwitch && <div className="review-as"><span>Reviewing as</span><select aria-label="Review as" value={persona} onChange={e => changePersona(e.target.value)} disabled={busy}>{personas.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}</select><small>Demo identities let you explore the full workflow.</small></div>}
      {locked && <div className="locked-note"><LockKeyhole size={16}/>{s.stale ? 'Outdated suggestions cannot receive new votes.' : s.status !== 'PENDING' ? 'This decision is final. Both original books remain intact.' : voted ? 'Your vote is in. Another reviewer must cast the next vote.' : 'Your account does not have the review scope.'}</div>}
      <div className="modal-actions"><button className="secondary" disabled={locked || busy} onClick={() => vote('REJECT')}><X size={16}/>Not a duplicate</button><button className="primary" disabled={locked || busy} onClick={() => vote('APPROVE')}><CheckCheck size={17}/>Yes, a duplicate</button></div>
    </div>
  </Modal>
}
export function SettingsDialog({ workspace, persona, run, busy, close, connected, exportData, reset }: {
  workspace: Workspace; persona: string; run: Run; busy: boolean; close: () => void; connected: () => void; exportData: () => void; reset: () => void
}) {
  const [base, setBase] = useState(workspace.connection?.base ?? import.meta.env.VITE_API_URL ?? location.origin)
  const [token, setToken] = useState('')
  const [advanced, setAdvanced] = useState(false)
  const connect = async (manual: boolean) => {
    if (await run('Opening workspace', () => manual ? workspace.connect(base, token) : workspace.publicSession(base, persona), 'Workspace connected')) connected()
  }
  return <Modal title="Your workspace, your way." eyebrow="WORKSPACE SETTINGS" onClose={close}>
    <div className="modal-body settings"><div className="connection-status"><Database size={22}/><div><strong>{workspace.mode === 'live' ? 'Connected to the shared workspace' : 'Personal browser demo'}</strong><p>{workspace.mode === 'live' ? 'Changes are saved to the server and visible to other visitors.' : 'Your personal copy lives in this browser. Other visitors cannot see these changes.'}</p></div></div>
      <section><h3>Open a shared workspace</h3><p className="subtle">Connect to a hosted Folio server. Public demo servers let you start exploring immediately.</p><label className="field-label">Server address<input type="url" value={base} onChange={e => setBase(e.target.value)} placeholder="https://your-folio-server.example"/></label>
        <button className="primary full-width" disabled={busy || !base} onClick={() => connect(false)}><Database size={16}/>Enter shared demo<ArrowRight size={16}/></button>
        <button className="text-link small" onClick={() => setAdvanced(!advanced)}>{advanced ? 'Hide account connection' : 'Have your own API account?'}<ArrowUpRight size={13}/></button>
        {advanced && <div className="advanced-connection"><label className="field-label">Access token<textarea value={token} onChange={e => setToken(e.target.value)} placeholder="Paste your JWT" rows={3} autoComplete="off" spellCheck={false}/></label><small>Tokens stay in memory and are cleared when the page reloads. Permissions come from your account.</small><button className="secondary full-width" disabled={!token.trim() || busy} onClick={() => connect(true)}>Connect with token</button></div>}
      </section>
      <section><h3>Your data</h3><button className="settings-row" onClick={exportData}><Download size={18}/><span><strong>Export workspace</strong><small>Download records and decisions as JSON. Credentials are excluded.</small></span><ArrowUpRight size={16}/></button>
        {workspace.mode === 'demo' ? <button className="settings-row danger-text" disabled={busy} onClick={reset}><RefreshCw size={18}/><span><strong>Reset personal demo</strong><small>Restore sample data or start with an empty catalog.</small></span><ArrowRight size={16}/></button> : <button className="settings-row" disabled={busy} onClick={() => { workspace.loadDemo(); connected() }}><BookIcon/><span><strong>Try a personal copy</strong><small>Switch to a separate browser demo. Shared data stays on the server.</small></span><ArrowRight size={16}/></button>}
      </section><p className="settings-disclaimer"><ShieldCheck size={15}/>Public demo reviewers are simulated identities, not independently verified people. Use fictional catalog data in this playground.</p>
    </div>
  </Modal>
}
function BookIcon() { return <FileJson size={18}/> }
export function ImportDialog({ busy, close, run, save }: { busy: boolean; close: () => void; run: Run; save: (input: BookInput) => Promise<void> }) {
  const [text, setText] = useState(''), [error, setError] = useState(''), [result, setResult] = useState('')
  const parse = (value: string) => {
    const json = JSON.parse(value)
    const input = Array.isArray(json) ? json : json.books
    return z.array(bookInputSchema).min(1).max(200).parse(Array.isArray(input) ? input.filter(b => !b.deleted) : input)
  }
  const submit = async () => {
    let books: BookInput[]
    try { books = parse(text); setError('') } catch (e) { setError(e instanceof z.ZodError ? 'Check the title, author, year and ISBN in every record (maximum 200 books).' : 'Use a JSON array of books, or a Folio export with a books field.'); return }
    let imported = 0
    const done = await run('Importing books', async () => { for (const book of books) { await save(book); imported++ } }, 'Books imported. Run analysis to find new connections.')
    setResult(done ? `Added ${imported} books.` : `Completed ${imported} of ${books.length} records. Refresh the catalog before retrying; earlier additions were saved.`)
    if (done) setText('')
  }
  return <Modal title="Bring your collection along." eyebrow="IMPORT BOOKS" onClose={close}><div className="modal-body form"><p className="subtle">Import up to 200 books as JSON. Each item becomes a new record; existing records and reviews are preserved.</p>
    <label className="upload-area"><Upload size={24}/><strong>Choose a JSON file</strong><small>Up to 1 MB · or paste below</small><input type="file" accept=".json,application/json" aria-label="Choose JSON file" onChange={async e => { const f = e.target.files?.[0]; if (!f) return; if (f.size > 1000000) { setError('Choose a file smaller than 1 MB.'); return }; setText(await f.text()); setError('') }}/></label>
    <label>JSON records<textarea aria-label="JSON records" rows={7} value={text} onChange={e => setText(e.target.value)} placeholder={'[\n  { "title": "A New Story", "author": "Ada Mercer",\n    "publicationYear": 2024, "isbn": null }\n]'}/></label>
    {error && <p className="form-error" role="alert">{error}</p>}{result && <div className="notice" role="status">{result}</div>}
    <div className="modal-actions"><button className="secondary" onClick={close}>Close</button><button className="primary" disabled={!text.trim() || busy} onClick={submit}><Upload size={16}/>Import books</button></div></div></Modal>
}
export function ResetDialog({ close, reset }: { close: () => void; reset: (empty: boolean) => void }) {
  return <Modal title="A fresh page." eyebrow="RESET PERSONAL DEMO" onClose={close}><div className="modal-body"><div className="notice warning"><CircleAlert size={20}/><span>This replaces the personal catalog and its reviews in this browser. Export a copy first if you want to keep your work. Shared server data is unaffected.</span></div><div className="reset-options"><button className="secondary" onClick={() => reset(false)}><RefreshCw size={18}/><span><strong>Restore sample collection</strong><small>Explore ready-made matching and review scenarios.</small></span></button><button className="secondary" onClick={() => reset(true)}><FileJson size={18}/><span><strong>Start with an empty catalog</strong><small>Create every record and decision yourself.</small></span></button></div></div></Modal>
}

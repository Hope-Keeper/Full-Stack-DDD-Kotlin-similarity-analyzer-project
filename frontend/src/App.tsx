import { useEffect, useRef, useState, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import {
  ArrowDownToLine, ArrowRight, ArrowUpRight, BookOpen, Check, CheckCheck, ChevronDown,
  CircleHelp, Clock3, Database, GitCompareArrows, LayoutDashboard, Leaf, LoaderCircle,
  Menu, Plus, RefreshCw, Search, Settings2, ShieldCheck, Sparkles, Upload, X, Activity as ActivityIcon,
} from 'lucide-react'
import { Workspace } from './workspace'
import { type Book, type Snapshot, type Suggestion, personas, reviewerName, visibleBooks } from './model'
import { Confidence, Cover, Empty, Pagination, PairTitle, Status, TextLink, date, time } from './components'
import { BookEditor, BookDetails, CompareDialog, SettingsDialog, ImportDialog, ResetDialog } from './dialogs'
import { MethodPage } from './method'

type Page = 'overview' | 'catalog' | 'reviews' | 'confirmed' | 'activity' | 'method'
type Dialog = { type: 'book'; book?: Book } | { type: 'detail'; id: string } | { type: 'compare'; id: string } | { type: 'settings' } | { type: 'import' } | { type: 'reset' } | null
const pageNames: Record<Page, string> = { overview: 'Overview', catalog: 'Book catalog', reviews: 'Review queue', confirmed: 'Confirmed matches', activity: 'Activity', method: 'How matching works' }
const isPage = (value: string): value is Page => value in pageNames
const initialPage = () => { const p = location.hash.slice(1); return isPage(p) ? p : 'overview' }
export type Run = (label: string, action: () => Promise<unknown> | unknown, success?: string) => Promise<boolean>
const defaultLive = import.meta.env.VITE_DEFAULT_MODE !== 'demo'

export default function App() {
  const [workspace] = useState(() => new Workspace())
  const [state, setState] = useState<Snapshot>(() => structuredClone(workspace.state))
  const [page, setPage] = useState<Page>(initialPage)
  const [dialog, setDialog] = useState<Dialog>(null)
  const [persona, setPersona] = useState('alex')
  const [busy, setBusy] = useState('')
  const [toast, setToast] = useState<{ text: string; error: boolean } | null>(null)
  const [query, setQuery] = useState('')
  const [filter, setFilter] = useState('PENDING')
  const [sort, setSort] = useState('score')
  const [pagination, setPagination] = useState(0)
  const [sidebar, setSidebar] = useState(false)
  const [starting, setStarting] = useState(defaultLive)
  const [startError, setStartError] = useState('')
  const started = useRef(false)
  const actionRunning = useRef(false)

  const sync = () => setState(structuredClone(workspace.state))
  const run: Run = async (label, action, success) => {
    if (actionRunning.current) return false
    actionRunning.current = true
    setBusy(label)
    try { await action(); sync(); if (success) setToast({ text: success, error: false }); return true }
    catch (error) {
      setToast({ text: error instanceof Error ? error.message : 'Something went wrong. Please try again.', error: true })
      try { if (workspace.mode === 'live') await workspace.refresh() } catch {}
      sync()
      return false
    } finally { actionRunning.current = false; setBusy('') }
  }
  useEffect(() => {
    if (started.current || !defaultLive) return
    started.current = true
    workspace.publicSession(import.meta.env.VITE_API_URL || location.origin, persona)
      .then(sync).catch(e => setStartError(e.message)).finally(() => setStarting(false))
  }, [])
  useEffect(() => {
    const onHash = () => { setPage(initialPage()); setQuery(''); setPagination(0) }
    window.addEventListener('hashchange', onHash)
    return () => window.removeEventListener('hashchange', onHash)
  }, [])
  useEffect(() => {
    if (!toast || toast.error) return
    const timer = setTimeout(() => setToast(null), 5500)
    return () => clearTimeout(timer)
  }, [toast])
  useEffect(() => {
    const onStorage = (e: StorageEvent) => { if (workspace.mode === 'demo' && e.key === 'folio.workspace.v1') { workspace.loadDemo(); sync() } }
    window.addEventListener('storage', onStorage)
    const timer = setInterval(() => {
      if (workspace.mode === 'live' && !busy && !starting) workspace.refresh().then(() => { workspace.notice = ''; sync() }).catch(error => { workspace.notice = error.message; sync() })
    }, 15000)
    return () => { window.removeEventListener('storage', onStorage); clearInterval(timer) }
  }, [busy, starting])
  const navigate = (p: Page) => { setPage(p); location.hash = p; setQuery(''); setPagination(0); setSidebar(false) }
  const changePersona = async (id: string) => {
    if (workspace.mode === 'live' && workspace.connection?.publicDemo) {
      if (await run('Switching reviewer', () => workspace.publicSession(workspace.connection!.base, id), 'Reviewer switched')) setPersona(id)
    } else setPersona(id)
  }
  const books = visibleBooks(state)
  const pending = state.suggestions.filter(s => !s.stale && s.status === 'PENDING')
  const confirmed = state.suggestions.filter(s => !s.stale && s.status === 'DUPLICATE')
  const completed = state.suggestions.filter(s => !s.stale && s.status !== 'PENDING')
  const currentPerson = personas.find(p => p.id === persona)!
  const subject = workspace.mode === 'live' ? workspace.connection?.subject ?? '' : persona
  const can = (scope: string) => workspace.can(scope)
  const analyze = () => run('Analyzing catalog', () => workspace.analyze(), 'Analysis complete. Your review queue is up to date.')
  const openCompare = (s: Suggestion) => setDialog({ type: 'compare', id: s.id })
  const filteredSuggestions = state.suggestions.filter(s =>
    (page === 'confirmed' ? !s.stale && s.status === 'DUPLICATE' : filter === 'ALL' || (filter === 'STALE' ? s.stale : !s.stale && s.status === filter)) &&
    [s.firstBookId, s.secondBookId].some(id => {
      const b = state.books.find(b => b.id === id)
      return (b?.title + ' ' + b?.author).toLowerCase().includes(query.toLowerCase())
    })
  ).sort((a, b) => sort === 'recent' ? b.createdAt.localeCompare(a.createdAt) : b.score - a.score || a.id.localeCompare(b.id))
  const filteredBooks = books.filter(b => (b.title + ' ' + b.author + ' ' + (b.isbn ?? '') + ' ' + (b.publicationYear ?? '')).toLowerCase().includes(query.toLowerCase()))
    .sort((a, b) => sort === 'recent' ? b.createdAt.localeCompare(a.createdAt) : a.title.localeCompare(b.title))
  const recordCount = page === 'catalog' ? filteredBooks.length : filteredSuggestions.length
  useEffect(() => { setPagination(p => Math.min(p, Math.max(0, Math.ceil(recordCount / 8) - 1))) }, [recordCount])
  const paged = <T,>(items: T[]) => items.slice(pagination * 8, (pagination + 1) * 8)
  const download = () => {
    const blob = new Blob([JSON.stringify({ ...state, exportedAt: new Date().toISOString() }, null, 2)], { type: 'application/json' })
    const url = URL.createObjectURL(blob), a = document.createElement('a')
    a.href = url; a.download = 'folio-workspace.json'; a.click(); URL.revokeObjectURL(url)
    setToast({ text: 'Workspace exported. No credentials are included.', error: false })
  }
  const searchBar = (placeholder: string) => <label className="search-field"><Search size={17}/><input aria-label={placeholder} placeholder={placeholder} value={query} onChange={e => { setQuery(e.target.value); setPagination(0) }}/>{query && <button aria-label="Clear search" onClick={() => setQuery('')}><X size={15}/></button>}</label>
  const table = (items: Suggestion[], compact = false) => <div className="table-scroll" tabIndex={0} role="region" aria-label="Book suggestions; scroll horizontally for more columns"><table className="suggestion-table"><thead><tr><th>Book pair</th><th>Similarity</th><th>Status</th><th>Reviews</th><th><span className="sr-only">Action</span></th></tr></thead>
    <tbody>{items.map(s => <tr key={s.id}><td><PairTitle suggestion={s} books={state.books} onOpen={() => openCompare(s)}/></td><td><Confidence value={s.score}/></td><td><Status suggestion={s}/></td><td><div className="review-dots">{[0, 1].map(i => <span key={i} className={s.reviews[i] ? 'filled' : ''}>{s.reviews[i] ? <Check size={11}/> : '·'}</span>)}<small>{s.reviews.length}/2{ s.reviews.length === 2 && s.status === 'PENDING' ? ' split' : ''}</small></div></td><td><button className="row-link" onClick={() => openCompare(s)}>{s.status === 'PENDING' && !s.stale ? 'Review' : 'View'}<ArrowUpRight size={14}/></button></td></tr>)}</tbody></table>{!compact && <Pagination page={pagination} total={filteredSuggestions.length} size={8} setPage={setPagination}/>}</div>

  const activity = [
    ...state.events.filter(e => e.kind === 'analysis' || e.kind === 'delete'),
    ...books.map(b => ({ id: 'book-' + b.id, kind: 'book' as const, title: b.revision ? 'Book updated' : 'Book added', detail: b.title, at: b.updatedAt })),
    ...state.suggestions.flatMap(s => s.reviews.map(r => ({ id: s.id + r.reviewerId, kind: 'review' as const, title: r.decision === 'APPROVE' ? 'Duplicate vote recorded' : 'Not-duplicate vote recorded', detail: reviewerName(r.reviewerId) + ' · ' + (state.books.find(b => b.id === s.firstBookId)?.title ?? 'Archived pair'), at: r.createdAt }))),
  ].sort((a, b) => b.at.localeCompare(a.at))
  const activityList = (limit: number) => <div className="activity-list">{activity.slice(0, limit).map(e => <div className="activity-item" key={e.id}><span className={'activity-icon ' + e.kind}>{e.kind === 'analysis' ? <Sparkles size={15}/> : e.kind === 'review' ? <CheckCheck size={15}/> : <BookOpen size={15}/>}</span><div><strong>{e.title}</strong><p>{e.detail}</p></div><time title={date(e.at)}>{time(e.at)}</time></div>)}</div>

  return <div className="app-shell">
    <a className="skip-link" href="#main-content">Skip to content</a>
    {sidebar && <button className="sidebar-scrim" aria-label="Close navigation" onClick={() => setSidebar(false)}/>}
    <aside className={'sidebar ' + (sidebar ? 'open' : '')}>
      <a className="brand" href="#overview" onClick={() => navigate('overview')}><span className="brand-mark">f<span>·</span></span><span>folio<small>BOOK DUPLICATE RESOLVER</small></span></a>
      <div className="workspace-label"><span className="workspace-icon"><BookOpen size={17}/></span><div>The reading room<small>Catalog workspace</small></div><ChevronDown size={14}/></div>
      <span className="nav-caption">WORKSPACE</span>
      <nav>{([
        ['overview', LayoutDashboard], ['catalog', BookOpen], ['reviews', GitCompareArrows],
        ['confirmed', CheckCheck], ['activity', Clock3],
      ] as const).map(([p, Icon]) => <button key={p} className={page === p ? 'active' : ''} onClick={() => navigate(p)}><Icon size={18}/><span>{pageNames[p]}</span>{p === 'reviews' && <b>{pending.length}</b>}</button>)}</nav>
      <div className="sidebar-bottom"><div className="quiet-card"><span className="tiny-logo"><Leaf size={18}/></span><strong>A little less duplication.<br/>A lot more clarity.</strong><p>Thoughtful tools for a well-kept collection.</p><button onClick={() => navigate('method')}>See how it works <ArrowUpRight size={14}/></button></div>
        <button className="sidebar-settings" onClick={() => setDialog({ type: 'settings' })}><Settings2 size={17}/>Workspace settings</button>
        <div className="sidebar-footer"><span className="status-dot"/>{workspace.mode === 'live' ? 'Connected to shared database' : 'Your personal demo workspace'}</div></div>
    </aside>
    <div className="main-wrap">
      <header className="topbar"><div className="breadcrumbs"><button className="mobile-menu icon-button" aria-label="Open navigation" onClick={() => setSidebar(true)}><Menu size={20}/></button><span>Workspace</span><span className="slash">/</span><strong>{pageNames[page]}</strong></div><div className="topbar-actions">
        <button className="mode-pill" onClick={() => setDialog({ type: 'settings' })}><span className="status-dot"/>{workspace.mode === 'live' ? 'Shared workspace' : 'Interactive demo'}</button>
        {workspace.mode === 'live' && <button className="icon-button" aria-label="Refresh workspace" disabled={!!busy} onClick={() => run('Refreshing workspace', () => workspace.refresh(), 'Workspace refreshed')}><RefreshCw size={17}/></button>}
        <button className="icon-button desktop-only" aria-label="How matching works" onClick={() => navigate('method')}><CircleHelp size={19}/></button>
        <div className="profile-control"><span className="avatar" style={{ background: currentPerson.color }}>{workspace.mode === 'live' && !workspace.connection?.publicDemo ? subject.slice(0, 2).toUpperCase() : currentPerson.initials}</span>
          {workspace.mode === 'live' && !workspace.connection?.publicDemo ? <strong>{subject}</strong> : <select aria-label="Current reviewer" value={persona} disabled={!!busy} onChange={e => changePersona(e.target.value)}>{personas.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}</select>}
        </div></div></header>
      <main id="main-content" tabIndex={-1}>
        {starting ? <div className="startup"><LoaderCircle className="spin" size={32}/><h2>Opening the reading room…</h2><p>Connecting to the shared catalog.</p></div> : startError ? <div className="startup"><Database size={32}/><h2>The workspace is taking a moment</h2><p>{startError}</p><div className="actions"><button className="primary" onClick={() => { setStarting(true); workspace.publicSession(import.meta.env.VITE_API_URL || location.origin, persona).then(() => { sync(); setStartError('') }).catch(e => setStartError(e.message)).finally(() => setStarting(false)) }}>Try again</button><button className="secondary" onClick={() => setDialog({ type: 'settings' })}>Connection settings</button></div></div> : <>
        {workspace.notice && <div className="notice warning">{workspace.notice}</div>}
        {page === 'overview' && <>
          <section className="hero"><div className="hero-copy"><span className="eyebrow"><span/>YOUR CATALOG, IN GOOD COMPANY</span><h1>A clearer catalog.<br/><em>One good decision at a time.</em></h1><p>Find the books that belong together. Compare similar records,<br className="desktop-only"/> gather a second opinion, and keep every story intact.</p>
            <div className="actions"><button className="primary" disabled={!!busy || !can('admin')} onClick={analyze}>{busy === 'Analyzing catalog' ? <LoaderCircle className="spin" size={17}/> : <Sparkles size={17}/>}Run analysis<ArrowRight size={16}/></button><button className="secondary" disabled={!can('catalog') || !!busy} onClick={() => setDialog({ type: 'book' })}><Plus size={17}/>Add a book</button></div>
            <div className="hero-note"><ShieldCheck size={14}/>Books stay intact. Only connections are made.</div></div>
            <div className="hero-art" aria-hidden="true"><div className="art-orbit"/><div className="art-star star-one">✳</div><div className="art-star star-two">✦</div><div className="hero-book hero-book-one"><span>THE<br/>CLOCKWORK<br/>ORCHARD</span><div className="book-line-art"><i/><i/><i/></div><small>MIRA VALE</small></div><div className="hero-book hero-book-two"><span>The Clockwork<br/><em>Orchrd</em></span><div className="book-line-art"><i/><i/><i/></div><small>MIRA VALE</small></div><div className="match-sticker"><span><Check size={16}/></span><div>Found a connection<small>98% similar</small></div></div></div>
          </section>
          <div className="stats-grid">
            {[
              { title: 'Books in catalog', count: books.length, icon: BookOpen, detail: 'Every record, preserved', page: 'catalog' as Page },
              { title: 'Awaiting review', count: pending.length, icon: GitCompareArrows, detail: 'A second look makes a difference', page: 'reviews' as Page },
              { title: 'Confirmed matches', count: confirmed.length, icon: CheckCheck, detail: 'Connected, never merged', page: 'confirmed' as Page },
              { title: 'Decisions made', count: completed.length, icon: ShieldCheck, detail: 'Two voices. One clear outcome.', page: 'activity' as Page },
            ].map(({ title, count, icon: Icon, detail, page: p }) => <button key={title} className="stat-card" onClick={() => navigate(p)}><div><span>{title}</span><Icon size={18}/></div><strong>{String(count).padStart(2, '0')}</strong><small>{detail}</small></button>)}
          </div>
          <section className="panel"><div className="section-heading"><div><h2>A few books worth a second look <span className="count-pill">{pending.length}</span></h2><p>Similar on the surface. You decide if they tell the same story.</p></div><TextLink onClick={() => navigate('reviews')}>View review queue</TextLink></div>
            {pending.length ? table([...pending].sort((a, b) => b.score - a.score).slice(0, 4), true) : <Empty title="Your queue is clear" action={<button className="secondary" disabled={!!busy || !can('admin')} onClick={analyze}><Sparkles size={16}/>Check for new matches</button>}>Add a few books and run an analysis to discover potential duplicates.</Empty>}
          </section>
          <div className="bottom-grid"><section className="panel"><div className="section-heading"><div><h2>Recently in the reading room</h2><p>Small actions, a better collection.</p></div><TextLink onClick={() => navigate('activity')}>All activity</TextLink></div>{activity.length ? activityList(3) : <Empty title="A fresh start">Your catalog activity will appear here.</Empty>}</section>
            <section className="method-card"><div className="method-card-icon"><GitCompareArrows size={22}/></div><span className="eyebrow">SIMILARITY WITH SUBSTANCE</span><h2>Less guesswork.<br/>More understanding.</h2><p>BK-tree search finds close neighbors. Levenshtein distance measures the difference. Your reviewers make the final call.</p><TextLink onClick={() => navigate('method')}>Explore the matching process</TextLink></section></div>
        </>}
        {page === 'catalog' && <>
          <PageHeader eyebrow="THE COLLECTION" title="Every book has a place." description="Add, explore and care for the records in your collection." actions={<><button className="secondary" onClick={() => setDialog({ type: 'import' })} disabled={!!busy || !can('catalog')}><Upload size={16}/>Import books</button><button className="primary" onClick={() => setDialog({ type: 'book' })} disabled={!!busy || !can('catalog')}><Plus size={17}/>Add a book</button></>}/>
          <section className="panel"><div className="toolbar">{searchBar('Search title, author, year or ISBN…')}<span className="subtle">{books.length} books</span><label className="sort-label">Sort<select aria-label="Sort catalog" value={sort === 'recent' ? 'recent' : 'title'} onChange={e => { setSort(e.target.value); setPagination(0) }}><option value="title">Title A–Z</option><option value="recent">Recently added</option></select></label></div>
            {filteredBooks.length ? <><div className="table-scroll"><table className="catalog-table"><thead><tr><th>Book</th><th>Author</th><th>Published</th><th>Connections</th><th>Revision</th><th/></tr></thead><tbody>{paged(filteredBooks).map(b => <tr key={b.id}><td><button className="book-title" onClick={() => setDialog({ type: 'detail', id: b.id })}><Cover book={b}/><span><strong>{b.title}</strong><small>{b.isbn ? 'ISBN ' + b.isbn : 'Catalog record'}</small></span></button></td><td>{b.author}</td><td>{b.publicationYear ?? '—'}</td><td>{confirmed.filter(s => [s.firstBookId, s.secondBookId].includes(b.id)).length ? <span className="badge duplicate">Connected</span> : <span className="subtle">No confirmed match</span>}</td><td><span className="revision">v{b.revision}</span></td><td><button className="icon-button" aria-label={'Open ' + b.title} onClick={() => setDialog({ type: 'detail', id: b.id })}><ArrowUpRight size={17}/></button></td></tr>)}</tbody></table></div><Pagination page={pagination} total={filteredBooks.length} size={8} setPage={setPagination}/></> : <Empty title={query ? 'No books found' : 'Make room for your first book'} action={query ? <button className="secondary" onClick={() => setQuery('')}>Clear search</button> : <button className="primary" disabled={!can('catalog')} onClick={() => setDialog({ type: 'book' })}><Plus size={16}/>Add a book</button>}>{query ? 'Try a different title, author, year or ISBN.' : 'Start with two similar records, then run an analysis to see the workflow in action.'}</Empty>}
          </section>
        </>}
        {(page === 'reviews' || page === 'confirmed') && <>
          <PageHeader eyebrow={page === 'reviews' ? 'A SECOND OPINION' : 'BETTER, TOGETHER'} title={page === 'reviews' ? 'Similar books. Thoughtful decisions.' : 'Connections you can trust.'} description={page === 'reviews' ? 'Compare each pair and add your voice. Two matching votes make it official.' : 'These pairs received two approvals. Every original record is preserved.'} actions={<button className="primary" disabled={!!busy || !can('admin')} onClick={analyze}><Sparkles size={17}/>Run analysis</button>}/>
          <section className="panel">{page === 'reviews' && <div className="tabs">{[['PENDING', 'Needs review'], ['DUPLICATE', 'Confirmed'], ['NOT_DUPLICATE', 'Not duplicates'], ['STALE', 'Outdated'], ['ALL', 'All pairs']].map(([key, label]) => <button className={filter === key ? 'active' : ''} key={key} onClick={() => { setFilter(key); setPagination(0) }}>{label}{key === 'PENDING' && <span>{pending.length}</span>}</button>)}</div>}
            <div className="toolbar">{searchBar('Find a book pair…')}<label className="sort-label">Sort<select aria-label="Sort suggestions" value={sort === 'recent' ? 'recent' : 'score'} onChange={e => { setSort(e.target.value); setPagination(0) }}><option value="score">Highest similarity</option><option value="recent">Newest first</option></select></label></div>
            {filteredSuggestions.length ? table(paged(filteredSuggestions)) : <Empty title={query ? 'No matching pairs' : page === 'confirmed' ? 'Good connections take two' : 'Nothing waiting here'} action={<button className="secondary" onClick={query ? () => setQuery('') : analyze} disabled={!query && (!can('admin') || !!busy)}>{query ? 'Clear search' : 'Run an analysis'}</button>}>{page === 'confirmed' ? 'Approve the same pair as two different demo reviewers to create a confirmed connection.' : 'Try another filter, or analyze your catalog for new candidates.'}</Empty>}
          </section><div className="inline-explainer"><ShieldCheck size={18}/><p>Editing or removing either book makes its previous suggestions outdated. Run another analysis to review the current records.</p></div>
        </>}
        {page === 'activity' && <>
          <PageHeader eyebrow="THE WORKSPACE JOURNAL" title="A collection, cared for." description="Follow book updates and reviewer decisions. Analysis and deletion events are shown for this browser session." actions={<button className="secondary" onClick={download}><ArrowDownToLine size={16}/>Export workspace</button>}/>
          <section className="panel">{activity.length ? activityList(200) : <Empty title="Your story starts here">Add a book or review a suggestion to begin.</Empty>}</section>
        </>}
        {page === 'method' && <MethodPage analysis={state.analysis} count={books.length}/>}
        <footer className="main-footer"><span><Leaf size={13}/>Made for careful collections.</span><span>{workspace.mode === 'live' ? 'Shared demo · changes are saved to the server' : 'Personal demo · changes stay in this browser'}<span className="footer-dot">·</span><button onClick={() => setDialog({ type: 'settings' })}>Workspace settings</button></span></footer>
        </>}
      </main>
    </div>
    {busy && <div className="busy-indicator" role="status"><LoaderCircle className="spin" size={17}/>{busy}…</div>}
    {toast && createPortal(<div className={'toast ' + (toast.error ? 'error' : '')} role={toast.error ? 'alert' : 'status'}><span>{toast.error ? <CircleHelp size={20}/> : <Check size={20}/>}</span><p>{toast.text}</p><button className="icon-button" onClick={() => setToast(null)} aria-label="Dismiss notification"><X size={16}/></button></div>, (dialog ? document.querySelector('dialog[open]') : null) ?? document.body)}
    {dialog?.type === 'book' && <BookEditor book={dialog.book} busy={!!busy} close={() => setDialog(null)} save={async (input, id, revision) => { if (await run('Saving book', () => workspace.save(input, id, revision), id ? 'Book updated. Previous suggestions are now outdated.' : 'Book added. Run analysis to discover matches.')) setDialog(null) }}/>}
    {dialog?.type === 'detail' && <BookDetails book={state.books.find(b => b.id === dialog.id && !b.deleted)} suggestions={state.suggestions} books={state.books} canEdit={can('catalog')} busy={!!busy} close={() => setDialog(null)} edit={b => setDialog({ type: 'book', book: b })} compare={openCompare} remove={async b => { if (await run('Removing book', () => workspace.remove(b), 'Book removed. Historical suggestions are preserved.')) setDialog(null) }}/>}
    {dialog?.type === 'compare' && <CompareDialog suggestion={state.suggestions.find(s => s.id === dialog.id)} books={state.books} subject={subject} canVote={can('review')} busy={!!busy} close={() => setDialog(null)} vote={decision => run('Recording review', () => workspace.vote(dialog.id, subject, decision), 'Your review has been recorded.')} persona={persona} changePersona={changePersona} canSwitch={workspace.mode === 'demo' || !!workspace.connection?.publicDemo}/>}
    {dialog?.type === 'settings' && <SettingsDialog workspace={workspace} persona={persona} run={run} busy={!!busy} close={() => setDialog(null)} connected={() => { sync(); setStartError(''); setDialog(null) }} exportData={download} reset={() => setDialog({ type: 'reset' })}/>}
    {dialog?.type === 'import' && <ImportDialog busy={!!busy} close={() => setDialog(null)} run={run} save={input => workspace.save(input)}/>}
    {dialog?.type === 'reset' && <ResetDialog close={() => setDialog(null)} reset={empty => { workspace.reset(empty); sync(); setPagination(0); setDialog(null); setToast({ text: empty ? 'Personal catalog cleared.' : 'Sample collection restored.', error: false }) }}/>}
  </div>
}
function PageHeader({ eyebrow, title, description, actions }: { eyebrow: string; title: string; description: string; actions?: ReactNode }) {
  return <div className="page-header"><div><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p>{description}</p></div><div className="actions">{actions}</div></div>
}

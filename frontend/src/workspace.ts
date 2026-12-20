import { z } from 'zod'
import { bookSchema, suggestionSchema, snapshotSchema, type Snapshot, type Mode, type BookInput, type Decision, type Book } from './model'
import { makeSeed } from './seed'
import { analyze, deleteBook, event, saveBook, vote, WorkspaceError } from './demo'

const STORAGE = 'folio.workspace.v1'
export interface Connection { base: string; token: string; subject: string; scopes: string[]; publicDemo: boolean }
const empty = (): Snapshot => ({ version: 1, books: [], suggestions: [], events: [], analysis: null })
export function parseToken(token: string) {
  try {
    const segment = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    const data = JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(segment), c => c.charCodeAt(0))))
    if (typeof data.sub !== 'string' || !data.sub.trim()) throw new Error()
    return { subject: data.sub as string, scopes: typeof data.scope === 'string' ? data.scope.split(' ') as string[] : [] }
  } catch { throw new WorkspaceError('That does not look like a JWT with a subject claim.') }
}
export function validateBase(input: string) {
  const url = new URL(input, window.location.origin)
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash) throw new WorkspaceError('Use an HTTP or HTTPS server URL without credentials, query or fragment.')
  if (window.location.protocol === 'https:' && url.protocol !== 'https:') throw new WorkspaceError('Use an HTTPS API when this page is served over HTTPS.')
  return url.toString().replace(/\/$/, '')
}
export class Workspace {
  public mode: Mode = 'demo'
  public connection: Connection | null = null
  public state: Snapshot = empty()
  public notice = ''
  private refreshVersion = 0
  constructor() { this.loadDemo() }
  loadDemo() {
    this.mode = 'demo'; this.connection = null; this.notice = ''
    try {
      const saved = localStorage.getItem(STORAGE)
      if (saved) {
        const parsed = snapshotSchema.safeParse(JSON.parse(saved))
        if (!parsed.success) throw new Error()
        this.state = parsed.data
      } else this.state = makeSeed()
    } catch { this.state = makeSeed(); this.notice = 'Browser storage is unavailable or invalid. A fresh demo is running in memory.' }
  }
  private persist(next: Snapshot) {
    this.state = next
    try { localStorage.setItem(STORAGE, JSON.stringify(next)) }
    catch { this.notice = 'Your changes are available in this tab, but could not be saved to browser storage. Export a copy before leaving.' }
  }
  private async request<T>(path: string, init: RequestInit = {}): Promise<T> {
    const c = this.connection
    if (!c) throw new WorkspaceError('Connect to a workspace first.', 401)
    let response: Response
    try {
      response = await fetch(c.base + path, { ...init, headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + c.token, ...init.headers }, signal: AbortSignal.timeout(30000) })
    } catch { throw new WorkspaceError('Cannot reach the server. Check the connection, server address and allowed CORS origin.', 503) }
    if (!response.ok) {
      const data = await response.json().catch(() => ({}))
      const fallback = response.status === 401 ? 'Your session expired. Reconnect to continue.' : response.status === 403 ? 'This account does not have permission for that action.' : 'The server could not complete this action.'
      throw new WorkspaceError(typeof data.detail === 'string' ? data.detail : fallback, response.status)
    }
    return response.status === 204 ? undefined as T : response.json()
  }
  async publicSession(base: string, persona: string) {
    const normalized = validateBase(base)
    let response: Response
    try {
      response = await fetch(normalized + '/api/demo/sessions', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ persona }), signal: AbortSignal.timeout(15000) })
    } catch { throw new WorkspaceError('Cannot open the shared workspace. Check that the server is running.', 503) }
    if (!response.ok) throw new WorkspaceError('Public demo access is unavailable. You can connect with your own API token in Workspace settings.', response.status)
    const { token } = z.object({ token: z.string() }).parse(await response.json())
    await this.connect(normalized, token, true)
  }
  async connect(base: string, token: string, publicDemo = false) {
    const previous = this.connection, previousMode = this.mode, previousState = this.state
    this.connection = { base: validateBase(base), token: token.trim(), ...parseToken(token.trim()), publicDemo }
    if (previousMode !== 'live' || previous?.base !== this.connection.base) this.state = empty()
    this.mode = 'live'
    try { await this.refresh() }
    catch (error) { this.connection = previous; this.mode = previousMode; this.state = previousState; throw error }
  }
  private async pages(path: string, maxPages: number): Promise<unknown[]> {
    const data: unknown[] = []
    for (let page = 0; page < maxPages; page++) {
      const result = z.array(z.unknown()).parse(await this.request(path + '?page=' + page + '&size=100'))
      data.push(...result)
      if (result.length < 100) return data
    }
    throw new WorkspaceError('This workspace is larger than the interactive demo limit. Use the paginated API to access the full dataset.')
  }
  async refresh() {
    if (this.mode === 'demo') return this.state
    const connection = this.connection
    const version = ++this.refreshVersion
    const [books, suggestions] = await Promise.all([this.pages('/api/books', 101), this.pages('/api/suggestions', 101)])
    if (connection !== this.connection || version !== this.refreshVersion) return this.state
    this.state = { ...this.state, books: z.array(bookSchema).parse(books), suggestions: z.array(suggestionSchema).parse(suggestions) }
    return this.state
  }
  async save(input: BookInput, id?: string, revision?: number) {
    if (this.mode === 'demo') this.persist(saveBook(this.state, input, id, revision))
    else {
      await this.request('/api/books' + (id ? '/' + encodeURIComponent(id) : ''), { method: id ? 'PUT' : 'POST', body: JSON.stringify({ ...input, ...(id ? { revision } : {}) }) })
      event(this.state, 'book', id ? 'Book updated' : 'Book added', input.title)
      await this.refresh()
    }
  }
  async remove(book: Book) {
    if (this.mode === 'demo') this.persist(deleteBook(this.state, book.id, book.revision))
    else {
      await this.request('/api/books/' + encodeURIComponent(book.id) + '?revision=' + book.revision, { method: 'DELETE' })
      event(this.state, 'delete', 'Book removed from catalog', book.title)
      await this.refresh()
    }
  }
  async analyze() {
    if (this.mode === 'demo') this.persist(analyze(this.state))
    else {
      this.state.analysis = await this.request('/api/admin/analysis', { method: 'POST' })
      event(this.state, 'analysis', 'Catalog analysis completed', `${this.state.analysis?.created} new suggestions`)
      await this.refresh()
    }
  }
  async vote(id: string, reviewer: string, decision: Decision) {
    if (this.mode === 'demo') this.persist(vote(this.state, id, reviewer, decision))
    else {
      await this.request('/api/suggestions/' + encodeURIComponent(id) + '/reviews', { method: 'POST', body: JSON.stringify({ decision }) })
      event(this.state, 'review', 'Review submitted', decision === 'APPROVE' ? 'Marked as a duplicate' : 'Marked as not a duplicate')
      await this.refresh()
    }
  }
  reset(emptyCatalog = false) {
    if (this.mode !== 'demo') throw new WorkspaceError('Shared data cannot be reset from this browser.')
    this.persist(emptyCatalog ? empty() : makeSeed())
  }
  can(scope: string) { return this.mode === 'demo' || !!this.connection?.scopes.includes(scope) }
}

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { Workspace, parseToken, validateBase } from './workspace'

const token = (sub = 'reviewer', scope = 'review') => 'header.' + Buffer.from(JSON.stringify({ sub, scope })).toString('base64url') + '.signature'
beforeEach(() => {
  const storage = new Map<string, string>()
  vi.stubGlobal('localStorage', { getItem: (key: string) => storage.get(key) ?? null, setItem: (key: string, value: string) => storage.set(key, value) })
  vi.stubGlobal('window', { location: { origin: 'https://folio.example', protocol: 'https:' } })
})
afterEach(() => vi.unstubAllGlobals())

describe('workspace connections', () => {
  it('reads Unicode reviewer names and rejects missing JWT subjects', () => {
    expect(parseToken(token('بازبین')).subject).toBe('بازبین')
    expect(() => parseToken(token(''))).toThrow('subject')
    expect(() => parseToken('not-a-token')).toThrow('subject')
  })
  it('rejects insecure and credential-bearing backend addresses', () => {
    expect(validateBase('https://api.example/')).toBe('https://api.example')
    expect(() => validateBase('http://api.example')).toThrow('HTTPS')
    expect(() => validateBase('https://user:password@api.example')).toThrow('credentials')
    expect(() => validateBase('https://api.example?secret=bad')).toThrow('query')
  })
  it('keeps a failed connection from replacing the personal workspace', async () => {
    const workspace = new Workspace(), previous = workspace.state
    vi.stubGlobal('fetch', vi.fn(async () => new Response('{}', { status: 401 })))
    await expect(workspace.connect('https://api.example', token())).rejects.toThrow('expired')
    expect(workspace.mode).toBe('demo')
    expect(workspace.state).toBe(previous)
    expect(workspace.connection).toBeNull()
  })
  it('loads real server data without mixing personal records or exporting tokens', async () => {
    const workspace = new Workspace()
    vi.stubGlobal('fetch', vi.fn(async () => new Response('[]', { status: 200 })))
    await workspace.connect('https://api.example', token())
    expect(workspace.mode).toBe('live')
    expect(workspace.state.books).toEqual([])
    expect(workspace.can('catalog')).toBe(false)
    expect(workspace.can('review')).toBe(true)
    expect(JSON.stringify(workspace.state)).not.toContain('.signature')
    expect(() => workspace.reset()).toThrow('cannot be reset')
  })
  it('reports server conflicts without altering catalog data', async () => {
    const workspace = new Workspace()
    vi.stubGlobal('fetch', vi.fn(async () => new Response('[]', { status: 200 })))
    await workspace.connect('https://api.example', token())
    const previous = workspace.state
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ detail: 'Revision changed; reload the record.' }), { status: 409 })))
    await expect(workspace.save({ title: 'Fictional', author: 'Example', publicationYear: null, isbn: null }, 'book', 0)).rejects.toThrow('Revision changed')
    expect(workspace.state).toBe(previous)
  })
})

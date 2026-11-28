import { useEffect, useMemo, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowDown, ArrowUp, Music, User, X } from 'lucide-react'
import { api } from '../../api/client'
import type { AwardDto, AwardRecipientType, SaveAwardRequest } from '../../types/api'

type AwardFormat = 1 | 3

interface SelectedRecipient {
  id: number
  name: string
  detail?: string
}

interface Status {
  type: 'success' | 'error'
  message: string
}

const currentYear = Math.min(2100, Math.max(1900, new Date().getFullYear()))

function recipientFromResult(award: AwardDto): SelectedRecipient[] {
  return [...award.results]
    .sort((a, b) => a.place - b.place)
    .flatMap(result => {
      if (award.recipientType === 'SONG' && result.song) {
        return [{
          id: result.song.songId,
          name: result.song.title,
          detail: result.song.artists.map(artist => artist.name).join(', '),
        }]
      }
      if (award.recipientType === 'ARTIST' && result.artist) {
        return [{ id: result.artist.artistId, name: result.artist.name }]
      }
      return []
    })
}

function resultLabel(award: AwardDto, index: number) {
  const result = award.results[index]
  if (result.song) {
    const artists = result.song.artists.map(artist => artist.name).join(', ')
    return `${result.song.title}${artists ? ` — ${artists}` : ''}`
  }
  return result.artist?.name ?? 'Onbekende ontvanger'
}

export function AwardManagement() {
  const queryClient = useQueryClient()
  const [selectedYear, setSelectedYear] = useState(currentYear)
  const [formYear, setFormYear] = useState(currentYear)
  const [name, setName] = useState('')
  const [recipientType, setRecipientType] = useState<AwardRecipientType>('SONG')
  const [format, setFormat] = useState<AwardFormat>(1)
  const [recipients, setRecipients] = useState<SelectedRecipient[]>([])
  const [search, setSearch] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [editingAwardId, setEditingAwardId] = useState<number | null>(null)
  const [originalYear, setOriginalYear] = useState<number | null>(null)
  const [status, setStatus] = useState<Status | null>(null)
  const [saving, setSaving] = useState(false)
  const [deletingAwardId, setDeletingAwardId] = useState<number | null>(null)

  const yearsQuery = useQuery({
    queryKey: ['awardYears'],
    queryFn: api.getAwardYears,
  })

  const awardsQuery = useQuery({
    queryKey: ['awards', selectedYear],
    queryFn: () => api.getAwards(selectedYear),
  })

  useEffect(() => {
    if (search.trim().length < 2) {
      setDebouncedSearch('')
      return
    }
    const timeout = window.setTimeout(() => setDebouncedSearch(search.trim()), 300)
    return () => window.clearTimeout(timeout)
  }, [search])

  const searchQuery = useQuery({
    queryKey: ['awardRecipientSearch', recipientType, debouncedSearch],
    queryFn: () => api.search(debouncedSearch),
    enabled: debouncedSearch.length >= 2,
  })

  const selectedIds = useMemo(() => new Set(recipients.map(recipient => recipient.id)), [recipients])
  const searchResults: SelectedRecipient[] = recipientType === 'SONG'
    ? (searchQuery.data?.songs ?? [])
      .filter(song => !selectedIds.has(song.songId))
      .map(song => ({
        id: song.songId,
        name: song.title,
        detail: song.artists.map(artist => artist.name).join(', '),
      }))
    : (searchQuery.data?.artists ?? [])
      .filter(artist => !selectedIds.has(artist.artistId))
      .map(artist => ({ id: artist.artistId, name: artist.name }))

  const yearOptions = Array.from(new Set([
    currentYear,
    selectedYear,
    ...(yearsQuery.data ?? []),
  ])).sort((a, b) => b - a)

  function resetForm(year = selectedYear) {
    setFormYear(year)
    setName('')
    setRecipientType('SONG')
    setFormat(1)
    setRecipients([])
    setSearch('')
    setDebouncedSearch('')
    setEditingAwardId(null)
    setOriginalYear(null)
    setStatus(null)
  }

  function changeManagementYear(year: number) {
    setSelectedYear(year)
    resetForm(year)
  }

  function changeRecipientType(type: AwardRecipientType) {
    setRecipientType(type)
    setRecipients([])
    setSearch('')
    setDebouncedSearch('')
    setStatus(null)
  }

  function changeFormat(nextFormat: AwardFormat) {
    setFormat(nextFormat)
    if (nextFormat === 1) setRecipients(current => current.slice(0, 1))
    setStatus(null)
  }

  function addRecipient(recipient: SelectedRecipient) {
    if (recipients.length >= format || selectedIds.has(recipient.id)) return
    setRecipients(current => [...current, recipient])
    setSearch('')
    setDebouncedSearch('')
    setStatus(null)
  }

  function removeRecipient(id: number) {
    setRecipients(current => current.filter(recipient => recipient.id !== id))
  }

  function moveRecipient(index: number, direction: -1 | 1) {
    setRecipients(current => {
      const target = index + direction
      if (target < 0 || target >= current.length) return current
      const next = [...current]
      ;[next[index], next[target]] = [next[target], next[index]]
      return next
    })
  }

  function editAward(award: AwardDto) {
    setEditingAwardId(award.awardId)
    setOriginalYear(selectedYear)
    setFormYear(selectedYear)
    setName(award.name)
    setRecipientType(award.recipientType)
    setFormat(award.results.length === 3 ? 3 : 1)
    setRecipients(recipientFromResult(award))
    setSearch('')
    setDebouncedSearch('')
    setStatus(null)
    window.scrollTo?.({ top: 0, behavior: 'smooth' })
  }

  async function refreshAwards(...years: number[]) {
    const uniqueYears = Array.from(new Set(years))
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['awardYears'] }),
      ...uniqueYears.map(year => queryClient.invalidateQueries({ queryKey: ['awards', year] })),
    ])
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setStatus(null)

    const trimmedName = name.trim()
    if (formYear < 1900 || formYear > 2100) {
      setStatus({ type: 'error', message: 'Jaar moet tussen 1900 en 2100 liggen.' })
      return
    }
    if (!trimmedName) {
      setStatus({ type: 'error', message: 'Vul een awardnaam in.' })
      return
    }
    if (recipients.length !== format || new Set(recipients.map(recipient => recipient.id)).size !== format) {
      setStatus({
        type: 'error',
        message: format === 3
          ? 'Selecteer drie verschillende ontvangers voor de top 3.'
          : 'Selecteer één winnaar.',
      })
      return
    }

    const request: SaveAwardRequest = {
      year: formYear,
      name: trimmedName,
      recipientType,
      recipientIds: recipients.map(recipient => recipient.id),
    }
    const wasEditing = editingAwardId !== null
    const oldYear = originalYear ?? formYear

    setSaving(true)
    try {
      if (editingAwardId === null) {
        await api.createAward(request)
      } else {
        await api.updateAward(editingAwardId, request)
      }
      await refreshAwards(oldYear, formYear)
      setSelectedYear(formYear)
      resetForm(formYear)
      setStatus({
        type: 'success',
        message: wasEditing ? 'Award bijgewerkt.' : 'Award aangemaakt.',
      })
    } catch (error) {
      setStatus({
        type: 'error',
        message: error instanceof Error ? error.message : 'Opslaan van de award is mislukt.',
      })
    } finally {
      setSaving(false)
    }
  }

  async function deleteAward(award: AwardDto) {
    if (!window.confirm(`Weet je zeker dat je “${award.name}” wilt verwijderen?`)) return

    setDeletingAwardId(award.awardId)
    setStatus(null)
    try {
      await api.deleteAward(award.awardId)
      await refreshAwards(selectedYear)
      if (editingAwardId === award.awardId) resetForm(selectedYear)
      setStatus({ type: 'success', message: 'Award verwijderd.' })
    } catch (error) {
      setStatus({
        type: 'error',
        message: error instanceof Error ? error.message : 'Verwijderen van de award is mislukt.',
      })
    } finally {
      setDeletingAwardId(null)
    }
  }

  const awards = awardsQuery.data?.awards ?? []

  return (
    <div className="space-y-8">
      <section>
        <h2 className="mb-4 text-lg font-semibold text-gray-900">
          {editingAwardId === null ? 'Award toevoegen' : 'Award bewerken'}
        </h2>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block text-sm font-medium text-gray-700">
              Jaar
              <input
                type="number"
                min={1900}
                max={2100}
                value={formYear}
                onChange={event => setFormYear(Number(event.target.value))}
                required
                className="mt-1 w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </label>
            <label className="block text-sm font-medium text-gray-700">
              Naam
              <input
                type="text"
                maxLength={100}
                value={name}
                onChange={event => setName(event.target.value)}
                required
                placeholder="Bijvoorbeeld Beste lyrics"
                className="mt-1 w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </label>
          </div>

          <fieldset>
            <legend className="mb-2 text-sm font-medium text-gray-700">Ontvangerstype</legend>
            <div className="flex gap-2">
              {([['SONG', 'Nummer'], ['ARTIST', 'Artiest']] as const).map(([value, label]) => (
                <label key={value} className="cursor-pointer">
                  <input
                    type="radio"
                    name="recipientType"
                    value={value}
                    checked={recipientType === value}
                    onChange={() => changeRecipientType(value)}
                    className="sr-only"
                  />
                  <span className={`block rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
                    recipientType === value ? 'bg-blue-600 text-white' : 'border border-gray-200 bg-white text-gray-700'
                  }`}>
                    {label}
                  </span>
                </label>
              ))}
            </div>
          </fieldset>

          <fieldset>
            <legend className="mb-2 text-sm font-medium text-gray-700">Formaat</legend>
            <div className="flex gap-2">
              {([1, 3] as AwardFormat[]).map(value => (
                <label key={value} className="cursor-pointer">
                  <input
                    type="radio"
                    name="format"
                    value={value}
                    checked={format === value}
                    onChange={() => changeFormat(value)}
                    className="sr-only"
                  />
                  <span className={`block rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
                    format === value ? 'bg-blue-600 text-white' : 'border border-gray-200 bg-white text-gray-700'
                  }`}>
                    Top {value}
                  </span>
                </label>
              ))}
            </div>
          </fieldset>

          <div>
            <label htmlFor="award-recipient-search" className="mb-1 block text-sm font-medium text-gray-700">
              {recipientType === 'SONG' ? 'Nummer zoeken' : 'Artiest zoeken'}
            </label>
            <div className="relative">
              <input
                id="award-recipient-search"
                type="search"
                value={search}
                onChange={event => setSearch(event.target.value)}
                disabled={recipients.length >= format}
                placeholder={recipients.length >= format ? 'Alle plaatsen zijn ingevuld' : 'Typ minimaal twee tekens'}
                className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 disabled:bg-gray-100"
              />
              {debouncedSearch.length >= 2 && recipients.length < format && (
                <div className="absolute z-20 mt-1 max-h-52 w-full overflow-y-auto rounded-lg border border-gray-200 bg-white shadow-lg">
                  {searchQuery.isLoading && <p className="px-3 py-3 text-sm text-gray-500">Zoeken…</p>}
                  {searchQuery.error && <p className="px-3 py-3 text-sm text-red-600">Zoeken is mislukt.</p>}
                  {!searchQuery.isLoading && !searchQuery.error && searchResults.length === 0 && (
                    <p className="px-3 py-3 text-sm text-gray-500">Geen resultaten gevonden.</p>
                  )}
                  {searchResults.map(result => (
                    <button
                      key={result.id}
                      type="button"
                      onClick={() => addRecipient(result)}
                      className="flex w-full items-center gap-3 border-b border-gray-100 px-3 py-2 text-left last:border-0 hover:bg-blue-50"
                    >
                      {recipientType === 'SONG'
                        ? <Music className="h-4 w-4 shrink-0 text-blue-500" aria-hidden="true" />
                        : <User className="h-4 w-4 shrink-0 text-blue-500" aria-hidden="true" />}
                      <span className="min-w-0">
                        <span className="block truncate text-sm font-medium text-gray-900">{result.name}</span>
                        {result.detail && <span className="block truncate text-xs text-gray-500">{result.detail}</span>}
                      </span>
                    </button>
                  ))}
                </div>
              )}
            </div>
          </div>

          <div className="space-y-2" aria-label="Geselecteerde ontvangers">
            {recipients.map((recipient, index) => (
              <div key={recipient.id} className="flex items-center gap-2 rounded-lg bg-blue-50 px-3 py-2">
                <span className="w-6 shrink-0 text-center text-sm font-bold text-blue-600">{index + 1}</span>
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-sm font-medium text-gray-900">{recipient.name}</span>
                  {recipient.detail && <span className="block truncate text-xs text-gray-500">{recipient.detail}</span>}
                </span>
                <button
                  type="button"
                  onClick={() => moveRecipient(index, -1)}
                  disabled={index === 0}
                  aria-label={`${recipient.name} omhoog`}
                  className="rounded p-1 text-gray-500 hover:bg-white disabled:opacity-30"
                >
                  <ArrowUp className="h-4 w-4" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  onClick={() => moveRecipient(index, 1)}
                  disabled={index === recipients.length - 1}
                  aria-label={`${recipient.name} omlaag`}
                  className="rounded p-1 text-gray-500 hover:bg-white disabled:opacity-30"
                >
                  <ArrowDown className="h-4 w-4" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  onClick={() => removeRecipient(recipient.id)}
                  aria-label={`${recipient.name} verwijderen`}
                  className="rounded p-1 text-red-500 hover:bg-white hover:text-red-700"
                >
                  <X className="h-4 w-4" aria-hidden="true" />
                </button>
              </div>
            ))}
            {recipients.length === 0 && (
              <p className="rounded-lg border border-dashed border-gray-300 px-3 py-4 text-center text-sm text-gray-500">
                Nog geen ontvanger geselecteerd.
              </p>
            )}
          </div>

          {status && (
            <p role={status.type === 'error' ? 'alert' : 'status'} className={`text-sm ${
              status.type === 'success' ? 'text-green-600' : 'text-red-600'
            }`}>
              {status.message}
            </p>
          )}

          <div className="flex gap-2">
            <button
              type="submit"
              disabled={saving}
              className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-blue-700 disabled:opacity-50"
            >
              {saving ? 'Opslaan…' : editingAwardId === null ? 'Award opslaan' : 'Wijzigingen opslaan'}
            </button>
            {editingAwardId !== null && (
              <button
                type="button"
                onClick={() => resetForm(selectedYear)}
                className="rounded-lg border border-gray-300 px-4 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50"
              >
                Annuleren
              </button>
            )}
          </div>
        </form>
      </section>

      <section className="border-t border-gray-200 pt-6">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-lg font-semibold text-gray-900">Awards beheren</h2>
          <label className="text-sm font-medium text-gray-700">
            Jaar
            <select
              value={selectedYear}
              onChange={event => changeManagementYear(Number(event.target.value))}
              className="ml-2 rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
            >
              {yearOptions.map(year => <option key={year} value={year}>{year}</option>)}
            </select>
          </label>
        </div>

        {awardsQuery.isLoading && <p className="py-6 text-center text-sm text-gray-500">Awards laden…</p>}
        {awardsQuery.error && <p className="py-6 text-center text-sm text-red-600">Awards laden is mislukt.</p>}
        {!awardsQuery.isLoading && !awardsQuery.error && awards.length === 0 && (
          <p className="rounded-lg bg-gray-50 px-4 py-6 text-center text-sm text-gray-500">
            Geen awards in {selectedYear}.
          </p>
        )}
        <div className="space-y-3">
          {awards.map(award => (
            <article key={award.awardId} className="rounded-xl border border-gray-200 p-4">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <h3 className="font-semibold text-gray-900">{award.name}</h3>
                  <p className="text-xs font-medium uppercase tracking-wide text-gray-400">
                    {award.recipientType === 'SONG' ? 'Nummer' : 'Artiest'} · Top {award.results.length}
                  </p>
                </div>
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => editAward(award)}
                    className="rounded-lg border border-gray-300 px-3 py-1.5 text-sm font-medium text-gray-700 hover:bg-gray-50"
                  >
                    Bewerken
                  </button>
                  <button
                    type="button"
                    onClick={() => deleteAward(award)}
                    disabled={deletingAwardId === award.awardId}
                    className="rounded-lg border border-red-200 px-3 py-1.5 text-sm font-medium text-red-600 hover:bg-red-50 disabled:opacity-50"
                  >
                    {deletingAwardId === award.awardId ? 'Verwijderen…' : 'Verwijderen'}
                  </button>
                </div>
              </div>
              <ol className="mt-3 space-y-1 text-sm text-gray-700">
                {award.results.map((result, index) => (
                  <li key={result.place}>
                    <span className="mr-2 font-bold text-blue-600">{result.place}.</span>
                    {resultLabel(award, index)}
                  </li>
                ))}
              </ol>
            </article>
          ))}
        </div>
      </section>
    </div>
  )
}

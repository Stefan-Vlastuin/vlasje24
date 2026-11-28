import { useEffect } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Award, Music, Pause, Play, Trophy, User } from 'lucide-react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../api/client'
import { ArtistLinks } from '../components/shared/ArtistLinks'
import { useAudioPlayer } from '../hooks/useAudioPlayer'
import type { AwardDto, AwardResultDto } from '../types/api'

function parseYear(value: string | undefined): number | null {
  if (!value || !/^\d{4}$/.test(value)) return null
  const year = Number(value)
  return year >= 1900 && year <= 2100 ? year : null
}

function Result({ result, showPlace }: { result: AwardResultDto; showPlace: boolean }) {
  const { playingId, toggle } = useAudioPlayer()
  const label = showPlace ? String(result.place) : 'Winnaar'

  if (result.song) {
    const song = result.song
    const isPlaying = playingId === song.songId

    return (
      <div className="relative flex items-center gap-3 rounded-xl bg-gray-50 p-3 transition-colors hover:bg-blue-50">
        <Link
          to={`/song/${song.songId}`}
          aria-label={`Open nummer ${song.title}`}
          className="absolute inset-0 z-0 cursor-pointer rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2"
        />
        <div className={`${showPlace ? 'w-7 text-lg' : 'w-16 text-xs'} pointer-events-none relative z-10 shrink-0 text-center font-bold text-blue-600`}>
          {label}
        </div>
        <div className="pointer-events-none relative z-10 h-14 w-14 shrink-0 overflow-hidden rounded-lg bg-gray-100 shadow-sm">
          {song.imageUrl ? (
            <img
              src={song.imageUrl}
              alt={`Cover van ${song.title}`}
              className="h-full w-full object-cover"
            />
          ) : (
            <span className="flex h-full w-full items-center justify-center">
              <Music className="h-6 w-6 text-gray-400" aria-hidden="true" />
            </span>
          )}
        </div>
        <div className="pointer-events-none relative z-10 min-w-0 flex-1">
          <div className="truncate font-semibold text-gray-900">{song.title}</div>
          <ArtistLinks artists={song.artists} className="pointer-events-auto block truncate text-sm text-gray-500" />
        </div>
        <button
          type="button"
          className={`relative z-10 shrink-0 rounded-full p-2 transition-colors sm:p-2.5 ${
            isPlaying
              ? 'bg-blue-600 text-white shadow-md hover:bg-blue-700'
              : 'bg-gray-100 text-gray-600 hover:bg-blue-100 hover:text-blue-700'
          } disabled:cursor-not-allowed disabled:opacity-40`}
          onClick={event => {
            event.stopPropagation()
            if (song.previewUrl) toggle(song.songId, song.previewUrl)
          }}
          disabled={!song.previewUrl}
          aria-label={`${isPlaying ? 'Pauzeren' : 'Afspelen'}: ${song.title}`}
          title={song.previewUrl ? (isPlaying ? 'Pauzeren' : 'Afspelen') : 'Geen preview beschikbaar'}
        >
          {isPlaying
            ? <Pause className="h-4 w-4 sm:h-5 sm:w-5" aria-hidden="true" />
            : <Play className="h-4 w-4 sm:h-5 sm:w-5" aria-hidden="true" />}
        </button>
      </div>
    )
  }

  if (result.artist) {
    return (
      <Link
        to={`/artist/${result.artist.artistId}`}
        className="flex items-center gap-3 rounded-xl bg-gray-50 p-3 transition-colors hover:bg-blue-50"
      >
        <div className={`${showPlace ? 'w-7 text-lg' : 'w-16 text-xs'} shrink-0 text-center font-bold text-blue-600`}>
          {label}
        </div>
        <span className="flex h-14 w-14 shrink-0 items-center justify-center rounded-full bg-blue-100">
          <User className="h-7 w-7 text-blue-500" aria-hidden="true" />
        </span>
        <span className="min-w-0 truncate font-semibold text-gray-900">{result.artist.name}</span>
      </Link>
    )
  }

  return null
}

function AwardCard({ award }: { award: AwardDto }) {
  const showPlace = award.results.length > 1

  return (
    <article className="rounded-2xl bg-white p-4 shadow-sm sm:p-5">
      <div className="mb-4 flex items-center gap-2">
        <Award className="h-5 w-5 shrink-0 text-blue-600" aria-hidden="true" />
        <h2 className="text-lg font-bold text-gray-900">{award.name}</h2>
      </div>
      <div className="space-y-2">
        {award.results.map(result => (
          <Result key={result.place} result={result} showPlace={showPlace} />
        ))}
      </div>
    </article>
  )
}

export function AwardsPage() {
  const { year: yearParam } = useParams<{ year: string }>()
  const navigate = useNavigate()
  const selectedYear = parseYear(yearParam)
  const hasInvalidYear = yearParam !== undefined && selectedYear === null

  const yearsQuery = useQuery({
    queryKey: ['awardYears'],
    queryFn: api.getAwardYears,
  })

  const awardsQuery = useQuery({
    queryKey: ['awards', selectedYear],
    queryFn: () => api.getAwards(selectedYear!),
    enabled: selectedYear !== null,
  })

  useEffect(() => {
    if (yearParam === undefined && yearsQuery.data?.length) {
      navigate(`/awards/${yearsQuery.data[0]}`, { replace: true })
    }
  }, [navigate, yearParam, yearsQuery.data])

  if (hasInvalidYear) {
    return (
      <div className="py-16 text-center">
        <h1 className="text-xl font-bold text-gray-900">Ongeldig awardjaar</h1>
        <p className="mt-2 text-gray-500">Kies een jaar tussen 1900 en 2100.</p>
        <Link to="/awards" className="mt-4 inline-block font-medium text-blue-600 hover:underline">
          Naar de awards
        </Link>
      </div>
    )
  }

  const isLoading = yearsQuery.isLoading || (selectedYear !== null && awardsQuery.isLoading)
  if (isLoading || (yearParam === undefined && yearsQuery.data?.length)) {
    return (
      <div className="flex items-center justify-center py-16" aria-label="Awards laden">
        <div className="h-10 w-10 animate-spin rounded-full border-b-2 border-blue-600" />
      </div>
    )
  }

  if (yearsQuery.error || awardsQuery.error) {
    return (
      <div className="py-16 text-center text-red-500" role="alert">
        Fout bij laden van de awards. Probeer het opnieuw.
      </div>
    )
  }

  const years = yearsQuery.data ?? []
  if (yearParam === undefined && years.length === 0) {
    return (
      <div className="py-16 text-center">
        <Trophy className="mx-auto h-12 w-12 text-gray-300" aria-hidden="true" />
        <h1 className="mt-4 text-xl font-bold text-gray-900">Nog geen awards</h1>
        <p className="mt-2 text-gray-500">Zodra de eerste awards bekend zijn, vind je ze hier.</p>
      </div>
    )
  }

  const yearOptions = selectedYear !== null && !years.includes(selectedYear)
    ? [selectedYear, ...years].sort((a, b) => b - a)
    : years
  const awards = awardsQuery.data?.awards ?? []

  return (
    <div>
      <div className="mb-5 flex items-center justify-between gap-4">
        <div>
          <p className="text-sm font-semibold uppercase tracking-wide text-blue-600">Jaaroverzicht</p>
          <h1 className="text-2xl font-bold text-gray-900">Awards {selectedYear}</h1>
        </div>
        <label className="text-sm font-medium text-gray-600">
          <span className="sr-only">Awardjaar</span>
          <select
            aria-label="Awardjaar"
            value={selectedYear ?? ''}
            onChange={event => navigate(`/awards/${event.target.value}`)}
            className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm text-gray-700 shadow-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          >
            {yearOptions.map(year => <option key={year} value={year}>{year}</option>)}
          </select>
        </label>
      </div>

      {awards.length === 0 ? (
        <div className="rounded-2xl bg-white px-5 py-12 text-center shadow-sm">
          <Trophy className="mx-auto h-10 w-10 text-gray-300" aria-hidden="true" />
          <h2 className="mt-3 font-bold text-gray-900">Geen awards in {selectedYear}</h2>
          <p className="mt-1 text-sm text-gray-500">Voor dit jaar zijn nog geen awards uitgereikt.</p>
        </div>
      ) : (
        <div className="space-y-4">
          {awards.map(award => <AwardCard key={award.awardId} award={award} />)}
        </div>
      )}
    </div>
  )
}

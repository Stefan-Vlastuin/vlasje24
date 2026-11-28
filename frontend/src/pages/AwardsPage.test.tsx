import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { api } from '../api/client'
import { createTestQueryClient } from '../test/test-utils'
import type { AwardsYearDto } from '../types/api'
import { AwardsPage } from './AwardsPage'

function LocationProbe() {
  const location = useLocation()
  return <output data-testid="location">{location.pathname}</output>
}

function renderPage(route: string) {
  const queryClient = createTestQueryClient()
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[route]}>
        <Routes>
          <Route path="/awards" element={<AwardsPage />} />
          <Route path="/awards/:year" element={<AwardsPage />} />
        </Routes>
        <LocationProbe />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

const awards2026: AwardsYearDto = {
  year: 2026,
  awards: [
    {
      awardId: 1,
      name: 'Beste nummer',
      recipientType: 'SONG',
      results: [
        {
          place: 1,
          song: {
            songId: 42,
            title: 'Licht',
            imageUrl: '/licht.jpg',
            previewUrl: null,
            artists: [{ artistId: 8, name: 'Maan' }],
          },
          artist: null,
        },
      ],
    },
    {
      awardId: 2,
      name: 'Beste artiesten',
      recipientType: 'ARTIST',
      results: [
        { place: 1, song: null, artist: { artistId: 10, name: 'Nova' } },
        { place: 2, song: null, artist: { artistId: 11, name: 'Echo' } },
        { place: 3, song: null, artist: { artistId: 12, name: 'Solis' } },
      ],
    },
  ],
}

describe('AwardsPage', () => {
  it('kiest op /awards het nieuwste beschikbare jaar', async () => {
    vi.spyOn(api, 'getAwardYears').mockResolvedValue([2026, 2024])
    const getAwards = vi.spyOn(api, 'getAwards').mockResolvedValue({ year: 2026, awards: [] })

    renderPage('/awards')

    await waitFor(() => expect(screen.getByTestId('location')).toHaveTextContent('/awards/2026'))
    expect(getAwards).toHaveBeenCalledWith(2026)
  })

  it('toont een nummerwinnaar en een top 3 artiesten met detailpagina-links', async () => {
    vi.spyOn(api, 'getAwardYears').mockResolvedValue([2026])
    vi.spyOn(api, 'getAwards').mockResolvedValue(awards2026)

    renderPage('/awards/2026')

    expect(await screen.findByRole('heading', { name: 'Beste nummer' })).toBeInTheDocument()
    expect(screen.getByText('Winnaar')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Licht' })).toHaveAttribute('href', '/song/42')
    expect(screen.getByRole('link', { name: 'Maan' })).toHaveAttribute('href', '/artist/8')
    expect(screen.getByRole('link', { name: /Nova/ })).toHaveAttribute('href', '/artist/10')
    expect(screen.getByRole('link', { name: /Echo/ })).toHaveAttribute('href', '/artist/11')
    expect(screen.getByRole('link', { name: /Solis/ })).toHaveAttribute('href', '/artist/12')
    expect(screen.getByText('1')).toBeInTheDocument()
    expect(screen.getByText('2')).toBeInTheDocument()
    expect(screen.getByText('3')).toBeInTheDocument()
  })

  it('navigeert via de jaarkeuze naar een ander awardjaar', async () => {
    vi.spyOn(api, 'getAwardYears').mockResolvedValue([2026, 2025])
    const getAwards = vi.spyOn(api, 'getAwards').mockImplementation(async year => ({ year, awards: [] }))
    const user = userEvent.setup()

    renderPage('/awards/2026')
    await screen.findByRole('heading', { name: 'Geen awards in 2026' })
    await user.selectOptions(screen.getByRole('combobox', { name: 'Awardjaar' }), '2025')

    await waitFor(() => expect(screen.getByTestId('location')).toHaveTextContent('/awards/2025'))
    await waitFor(() => expect(getAwards).toHaveBeenCalledWith(2025))
  })

  it('toont lege toestanden voor geen awardjaren en voor een leeg gekozen jaar', async () => {
    vi.spyOn(api, 'getAwardYears').mockResolvedValue([])
    const getAwards = vi.spyOn(api, 'getAwards').mockResolvedValue({ year: 2025, awards: [] })

    const firstRender = renderPage('/awards')
    expect(await screen.findByRole('heading', { name: 'Nog geen awards' })).toBeInTheDocument()
    expect(getAwards).not.toHaveBeenCalled()
    firstRender.unmount()

    renderPage('/awards/2025')
    expect(await screen.findByRole('heading', { name: 'Geen awards in 2025' })).toBeInTheDocument()
  })

  it('toont een foutmelding wanneer ophalen mislukt', async () => {
    vi.spyOn(api, 'getAwardYears').mockRejectedValue(new Error('offline'))

    renderPage('/awards')

    expect(await screen.findByRole('alert')).toHaveTextContent('Fout bij laden van de awards')
  })
})

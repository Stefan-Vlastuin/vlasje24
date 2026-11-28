import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { api } from '../../api/client'
import { createTestQueryClient } from '../../test/test-utils'
import type { AwardDto } from '../../types/api'
import { AwardManagement } from './AwardManagement'

const year = Math.min(2100, Math.max(1900, new Date().getFullYear()))

const songAward: AwardDto = {
  awardId: 7,
  name: 'Beste nummer',
  recipientType: 'SONG',
  results: [
    {
      place: 1,
      song: {
        songId: 42,
        title: 'Licht',
        imageUrl: null,
        previewUrl: null,
        artists: [{ artistId: 8, name: 'Maan' }],
      },
      artist: null,
    },
  ],
}

function renderManagement() {
  const queryClient = createTestQueryClient()
  const result = render(
    <QueryClientProvider client={queryClient}>
      <AwardManagement />
    </QueryClientProvider>,
  )
  return { ...result, queryClient }
}

async function selectSong(user: ReturnType<typeof userEvent.setup>) {
  await user.type(screen.getByRole('searchbox', { name: 'Nummer zoeken' }), 'Li')
  await user.click(await screen.findByRole('button', { name: /Licht/ }))
}

describe('AwardManagement', () => {
  beforeEach(() => {
    vi.spyOn(api, 'getAwardYears').mockResolvedValue([year])
    vi.spyOn(api, 'getAwards').mockResolvedValue({ year, awards: [] })
    vi.spyOn(api, 'search').mockResolvedValue({
      songs: [{
        songId: 42,
        title: 'Licht',
        imageUrl: null,
        previewUrl: null,
        artists: [{ artistId: 8, name: 'Maan' }],
      }],
      artists: [{ artistId: 8, name: 'Maan' }],
    })
  })

  it('wist geselecteerde ontvangers bij wisselen van nummer naar artiest', async () => {
    const user = userEvent.setup()
    renderManagement()

    await selectSong(user)
    const selected = screen.getByLabelText('Geselecteerde ontvangers')
    expect(within(selected).getByText('Licht')).toBeInTheDocument()

    await user.click(screen.getByRole('radio', { name: 'Artiest' }))

    expect(screen.getByRole('searchbox', { name: 'Artiest zoeken' })).toBeInTheDocument()
    expect(within(selected).queryByText('Licht')).not.toBeInTheDocument()
    expect(within(selected).getByText('Nog geen ontvanger geselecteerd.')).toBeInTheDocument()
  })

  it('vereist voor een top 3 precies drie verschillende ontvangers', async () => {
    const createAward = vi.spyOn(api, 'createAward')
    const user = userEvent.setup()
    renderManagement()

    await user.type(screen.getByRole('textbox', { name: 'Naam' }), 'Beste lyrics')
    await user.click(screen.getByRole('radio', { name: 'Top 3' }))
    await selectSong(user)
    await user.click(screen.getByRole('button', { name: 'Award opslaan' }))

    expect(screen.getByRole('alert')).toHaveTextContent('Selecteer drie verschillende ontvangers')
    expect(createAward).not.toHaveBeenCalled()
  })

  it('maakt een award aan en ververst de publieke awardqueries', async () => {
    const getAwardYears = vi.mocked(api.getAwardYears)
    const getAwards = vi.mocked(api.getAwards)
    const createAward = vi.spyOn(api, 'createAward').mockResolvedValue(songAward)
    const user = userEvent.setup()
    renderManagement()
    await screen.findByText(`Geen awards in ${year}.`)

    await user.type(screen.getByRole('textbox', { name: 'Naam' }), 'Beste nummer')
    await selectSong(user)
    await user.click(screen.getByRole('button', { name: 'Award opslaan' }))

    expect(await screen.findByRole('status')).toHaveTextContent('Award aangemaakt')
    expect(createAward).toHaveBeenCalledWith({
      year,
      name: 'Beste nummer',
      recipientType: 'SONG',
      recipientIds: [42],
    })
    await waitFor(() => expect(getAwardYears.mock.calls.length).toBeGreaterThan(1))
    await waitFor(() => expect(getAwards.mock.calls.length).toBeGreaterThan(1))
  })

  it('bewerkt een award volledig en invalideert het oude en nieuwe jaar', async () => {
    vi.mocked(api.getAwards).mockResolvedValue({ year, awards: [songAward] })
    vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
    const movedYear = year === 1900 ? 1901 : year - 1
    const updateAward = vi.spyOn(api, 'updateAward').mockResolvedValue({
      ...songAward,
      name: 'Nieuwe naam',
    })
    const user = userEvent.setup()
    const { queryClient } = renderManagement()
    const invalidateQueries = vi.spyOn(queryClient, 'invalidateQueries')

    await user.click(await screen.findByRole('button', { name: 'Bewerken' }))
    const nameInput = screen.getByRole('textbox', { name: 'Naam' })
    await user.clear(nameInput)
    await user.type(nameInput, 'Nieuwe naam')
    const yearInput = screen.getByRole('spinbutton', { name: 'Jaar' })
    await user.clear(yearInput)
    await user.type(yearInput, String(movedYear))
    await user.click(screen.getByRole('button', { name: 'Wijzigingen opslaan' }))

    expect(await screen.findByRole('status')).toHaveTextContent('Award bijgewerkt')
    expect(updateAward).toHaveBeenCalledWith(7, {
      year: movedYear,
      name: 'Nieuwe naam',
      recipientType: 'SONG',
      recipientIds: [42],
    })
    expect(invalidateQueries).toHaveBeenCalledWith({ queryKey: ['awardYears'] })
    expect(invalidateQueries).toHaveBeenCalledWith({ queryKey: ['awards', year] })
    expect(invalidateQueries).toHaveBeenCalledWith({ queryKey: ['awards', movedYear] })
  })

  it('verwijdert een award na bevestiging en ververst het getoonde jaar', async () => {
    vi.mocked(api.getAwards).mockResolvedValue({ year, awards: [songAward] })
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    const deleteAward = vi.spyOn(api, 'deleteAward').mockResolvedValue(undefined)
    const user = userEvent.setup()
    const { queryClient } = renderManagement()
    const invalidateQueries = vi.spyOn(queryClient, 'invalidateQueries')

    await user.click(await screen.findByRole('button', { name: 'Verwijderen' }))

    expect(await screen.findByRole('status')).toHaveTextContent('Award verwijderd')
    expect(deleteAward).toHaveBeenCalledWith(7)
    expect(invalidateQueries).toHaveBeenCalledWith({ queryKey: ['awardYears'] })
    expect(invalidateQueries).toHaveBeenCalledWith({ queryKey: ['awards', year] })
  })
})

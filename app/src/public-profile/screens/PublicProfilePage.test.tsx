import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { expectNoA11yViolations } from '../../test/axe'
import { createInMemoryLocationsApi } from '../api/inMemoryLocationsApi'
import type { CityWithZones } from '../api/inMemoryLocationsApi'
import { createInMemoryPublicProfileApi } from '../api/inMemoryPublicProfileApi'
import { PublicProfileApiError } from '../api/publicProfileApi'
import type { PublicProfile, PublicProfileApi } from '../api/publicProfileApi'
import type { LocationsApi } from '../api/locationsApi'
import { resolveTileSource } from '../map/mapTiles'
import { createFakeMap, FAKE_CENTER } from '../test/fakeMapView'
import { PublicProfilePage } from './PublicProfilePage'
import type { ProfileTab } from './PublicProfilePage'

const CITIES: CityWithZones[] = [
  {
    id: 'quito',
    name: 'Quito',
    zones: [
      { id: 'inaquito', name: 'Iñaquito', type: 'URBAN' },
      { id: 'calderon', name: 'Calderón', type: 'RURAL' },
    ],
  },
  { id: 'guayaquil', name: 'Guayaquil', zones: [{ id: 'tarqui', name: 'Tarqui', type: 'URBAN' }] },
]

const PHOTO = { id: 'p1', url: '/api/v1/public/complex/photos/p1', cover: true }

interface Setup {
  api?: PublicProfileApi
  locationsApi?: LocationsApi
  canEdit?: boolean
  tab?: ProfileTab
}

function renderPage({ api = createInMemoryPublicProfileApi({ cities: CITIES, profile: { name: 'Canchas El Sol' } }), locationsApi = createInMemoryLocationsApi({ cities: CITIES }), canEdit = true, tab = 'data' }: Setup = {}) {
  const user = userEvent.setup()
  const map = createFakeMap()
  const onTabChange = vi.fn()
  const result = render(
    <PublicProfilePage
      api={api}
      locationsApi={locationsApi}
      canEdit={canEdit}
      tiles={resolveTileSource(undefined)}
      createMapView={map.factory}
      tab={tab}
      onTabChange={onTabChange}
    />,
  )
  return { user, map, api, onTabChange, ...result }
}

async function chooseLocation(user: ReturnType<typeof userEvent.setup>, city: string, zone: string) {
  const citySelect = await screen.findByRole('combobox', { name: 'Ciudad' })
  await waitFor(() => expect(citySelect).toBeEnabled())
  await user.selectOptions(citySelect, city)
  const zoneSelect = screen.getByRole('combobox', { name: 'Zona' })
  await waitFor(() => expect(zoneSelect).toBeEnabled())
  await user.selectOptions(zoneSelect, zone)
}

describe('PublicProfilePage · Datos y ubicación (W1)', () => {
  it('shows the skeleton, then what is missing to appear in the search (criterion 9)', async () => {
    renderPage()

    expect(screen.getByText('Cargando el perfil…')).toBeInTheDocument()
    const status = await screen.findByRole('status', { name: '' })
    expect(status).toHaveTextContent('Tu complejo todavía no aparece en la búsqueda.')
    expect(status).toHaveTextContent('Falta: dirección · ubicación · zona · fotos')
    expect(screen.getByRole('textbox', { name: 'Nombre del complejo' })).toHaveValue('Canchas El Sol')
    expect(screen.getByText('Aún no marcaste la ubicación.')).toBeInTheDocument()
    await expectNoA11yViolations(document.body)
  })

  it('validates the required fields in Spanish and moves the focus to the first error', async () => {
    const { user } = renderPage()
    const name = await screen.findByRole('textbox', { name: 'Nombre del complejo' })

    await user.clear(name)
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(screen.getByText('Escribe el nombre del complejo.')).toBeInTheDocument()
    expect(screen.getByText('Escribe la dirección exacta.')).toBeInTheDocument()
    expect(screen.getByText('Elige la ciudad.')).toBeInTheDocument()
    expect(screen.getByText('Elige la zona.')).toBeInTheDocument()
    expect(screen.getByText('Marca la ubicación en el mapa.')).toBeInTheDocument()
    expect(name).toHaveFocus()
    expect(name).toHaveAccessibleDescription('Escribe el nombre del complejo.')
  })

  it('chains the zone to the city and clears the zone when the city changes', async () => {
    const { user } = renderPage()
    const zone = await screen.findByRole('combobox', { name: 'Zona' })
    expect(zone).toBeDisabled()
    expect(zone).toHaveAccessibleDescription('Primero elige la ciudad.')

    await chooseLocation(user, 'Quito', 'Iñaquito')
    expect(within(zone).getAllByRole('option').map((option) => option.textContent)).toEqual(['Elige la zona', 'Calderón', 'Iñaquito'])

    await user.selectOptions(screen.getByRole('combobox', { name: 'Ciudad' }), 'Guayaquil')
    expect(zone).toHaveValue('')
  })

  it('places the point with a click, without a pointer from the center, and nudges it', async () => {
    const { user, map } = renderPage()
    await screen.findByRole('textbox', { name: 'Dirección exacta' })
    await map.created()

    act(() => map.click({ latitude: -0.1765, longitude: -78.4802 }))
    expect(screen.getByText('Punto: -0.176500, -78.480200')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Colocar en el centro del mapa' }))
    expect(screen.getByText(`Punto: ${FAKE_CENTER.latitude.toFixed(6)}, ${FAKE_CENTER.longitude.toFixed(6)}`)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Mover marcador al norte' }))
    expect(screen.getByText('Punto: -0.180553, -78.467838')).toBeInTheDocument()
    expect(screen.getByText('Ubicación marcada en -0.180553, -78.467838')).toBeInTheDocument()
    expect(map.view.showPoint).toHaveBeenLastCalledWith({ latitude: -0.180553, longitude: -78.467838 })
  })

  it('saves name, address, city, zone and only latitude and longitude, then shows the new status (criterion 8)', async () => {
    const api = createInMemoryPublicProfileApi({ cities: CITIES, profile: { name: 'Canchas El Sol' }, photos: [PHOTO] })
    const update = vi.spyOn(api, 'updateProfile')
    const { user, map } = renderPage({ api })

    await user.type(await screen.findByRole('textbox', { name: 'Dirección exacta' }), 'Av. Amazonas N34-120')
    await chooseLocation(user, 'Quito', 'Iñaquito')
    act(() => map.click({ latitude: -0.1765, longitude: -78.4802 }))
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByText('Cambios guardados. Pueden tardar un momento en verse en la búsqueda.')).toBeInTheDocument()
    expect(update).toHaveBeenCalledWith({
      name: 'Canchas El Sol',
      address: 'Av. Amazonas N34-120',
      neighborhood: null,
      latitude: -0.1765,
      longitude: -78.4802,
      cityId: 'quito',
      zoneId: 'inaquito',
    })
    expect(screen.getByText('Tu complejo aparece en la búsqueda.')).toBeInTheDocument()
  })

  it('blocks the form while saving and keeps what was written when saving fails', async () => {
    const api = createInMemoryPublicProfileApi({ cities: CITIES, profile: { name: 'Canchas El Sol' } })
    let rejectSave: (error: Error) => void = () => undefined
    vi.spyOn(api, 'updateProfile').mockImplementation(() => new Promise((_, reject) => (rejectSave = reject)))
    const { user, map } = renderPage({ api })

    await user.type(await screen.findByRole('textbox', { name: 'Dirección exacta' }), 'Av. Amazonas')
    await chooseLocation(user, 'Quito', 'Iñaquito')
    act(() => map.click({ latitude: -0.1765, longitude: -78.4802 }))
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(screen.getByRole('button', { name: 'Guardando…' })).toHaveAttribute('aria-busy', 'true')
    expect(screen.getByRole('textbox', { name: 'Dirección exacta' })).toBeDisabled()

    act(() => rejectSave(new PublicProfileApiError('NETWORK_ERROR', 'offline')))
    expect(await screen.findByRole('alert')).toHaveTextContent('No pudimos guardar los cambios. Inténtalo de nuevo.')
    expect(screen.getByRole('textbox', { name: 'Dirección exacta' })).toHaveValue('Av. Amazonas')
  })

  it('shows the Spanish text of the contract when the api rejects the location', async () => {
    const api = createInMemoryPublicProfileApi({ cities: CITIES, profile: { name: 'Canchas El Sol' } })
    vi.spyOn(api, 'updateProfile').mockRejectedValue(new PublicProfileApiError('LOCATION_INVALID', 'zone of another city'))
    const { user, map } = renderPage({ api })

    await user.type(await screen.findByRole('textbox', { name: 'Dirección exacta' }), 'Av. Amazonas')
    await chooseLocation(user, 'Quito', 'Iñaquito')
    act(() => map.click({ latitude: -0.1765, longitude: -78.4802 }))
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Elige una ciudad y una zona válidas de la lista.')
  })

  it('offers a retry when the profile does not load', async () => {
    const api = createInMemoryPublicProfileApi({ cities: CITIES })
    vi.spyOn(api, 'getProfile').mockRejectedValueOnce(new PublicProfileApiError('NETWORK_ERROR', 'offline'))
    const { user } = renderPage({ api })

    expect(await screen.findByRole('alert')).toHaveTextContent('No pudimos cargar el perfil.')
    await user.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('textbox', { name: 'Nombre del complejo' })).toBeInTheDocument()
  })

  it('keeps the saved point and lets the form be used when the map does not load', async () => {
    const api = createInMemoryPublicProfileApi({ cities: CITIES, profile: { name: 'Canchas El Sol', latitude: -0.1765, longitude: -78.4802 } })
    const { user, map } = renderPage({ api })
    await screen.findByRole('textbox', { name: 'Nombre del complejo' })
    await map.created()

    act(() => map.failTiles())
    expect(screen.getByRole('alert')).toHaveTextContent('No pudimos cargar el mapa.')
    expect(screen.getByText('Punto: -0.176500, -78.480200')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Reintentar' }))
    expect(map.view.reloadTiles).toHaveBeenCalled()
    expect(screen.queryByText('No pudimos cargar el mapa.')).not.toBeInTheDocument()
  })

  it('is read-only for roles that cannot edit', async () => {
    const { map } = renderPage({ canEdit: false })

    expect(await screen.findByText('Solo lectura')).toBeInTheDocument()
    expect(screen.getByRole('textbox', { name: 'Nombre del complejo' })).toBeDisabled()
    expect(screen.queryByRole('button', { name: 'Guardar cambios' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Colocar en el centro del mapa' })).not.toBeInTheDocument()
    await map.created()
    expect(map.options().editable).toBe(false)
  })
})

describe('PublicProfilePage · tabs', () => {
  it('changes tab with the arrows', async () => {
    const { user, onTabChange } = renderPage()
    const dataTab = screen.getByRole('tab', { name: 'Datos y ubicación' })
    expect(dataTab).toHaveAttribute('aria-selected', 'true')

    dataTab.focus()
    await user.keyboard('{ArrowRight}')

    expect(onTabChange).toHaveBeenCalledWith('photos')
  })

  it('asks before leaving with unsaved changes', async () => {
    const { user, onTabChange } = renderPage()
    await user.type(await screen.findByRole('textbox', { name: 'Dirección exacta' }), 'Av. Amazonas')

    await user.click(screen.getByRole('tab', { name: 'Fotos' }))
    const dialog = screen.getByRole('dialog', { name: '¿Descartar los cambios?' })
    await user.click(within(dialog).getByRole('button', { name: 'Seguir editando' }))
    expect(onTabChange).not.toHaveBeenCalled()
    expect(screen.getByRole('textbox', { name: 'Dirección exacta' })).toHaveValue('Av. Amazonas')

    await user.click(screen.getByRole('tab', { name: 'Fotos' }))
    await user.click(screen.getByRole('button', { name: 'Descartar cambios' }))
    expect(onTabChange).toHaveBeenCalledWith('photos')
  })

  it('refreshes what is missing after the photos are saved', async () => {
    const api = createInMemoryPublicProfileApi({
      cities: CITIES,
      profile: { name: 'Canchas El Sol', address: 'Av. Amazonas', latitude: -0.1765, longitude: -78.4802, city: { id: 'quito', name: 'Quito' }, zone: { id: 'inaquito', name: 'Iñaquito' } },
      photos: [PHOTO, { ...PHOTO, id: 'p2', cover: false }],
    })
    const profileBefore: PublicProfile = { ...(await api.getProfile()), visibleInSearch: false, complete: false, missing: ['PHOTO'] }
    vi.spyOn(api, 'getProfile').mockResolvedValueOnce(profileBefore)
    const { user } = renderPage({ api, tab: 'photos' })
    expect(await screen.findByText('Falta: fotos')).toBeInTheDocument()

    await user.click(await screen.findByRole('button', { name: 'Usar como portada (foto 2)' }))
    await user.click(screen.getByRole('button', { name: 'Guardar fotos' }))

    expect(await screen.findByText('Tu complejo aparece en la búsqueda.')).toBeInTheDocument()
  })
})

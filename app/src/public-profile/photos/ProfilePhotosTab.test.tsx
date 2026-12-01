import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { expectNoA11yViolations } from '../../test/axe'
import { createInMemoryPublicProfileApi } from '../api/inMemoryPublicProfileApi'
import { PublicProfileApiError } from '../api/publicProfileApi'
import type { Photo, PublicProfileApi } from '../api/publicProfileApi'
import { MAX_PHOTO_BYTES } from '../model/photoFile'
import { disguisedGifFile, jpegFile, pngFile, webpFile } from '../test/photoFiles'
import { ProfilePhotosTab } from './ProfilePhotosTab'
import type { PreviewUrls } from './previewUrls'

const savedPhotos = (count: number): Photo[] =>
  Array.from({ length: count }, (_, index) => ({ id: `p${index + 1}`, url: `/api/v1/public/complex/photos/p${index + 1}`, cover: index === 0 }))

function renderTab({ api = createInMemoryPublicProfileApi({ cities: [] }), canEdit = true }: { api?: PublicProfileApi; canEdit?: boolean } = {}) {
  const user = userEvent.setup()
  let created = 0
  const previewUrls: PreviewUrls = { create: vi.fn(() => `blob:preview-${++created}`), revoke: vi.fn() }
  const onSaved = vi.fn()
  const onDirtyChange = vi.fn()
  const result = render(
    <main>
      <ProfilePhotosTab api={api} canEdit={canEdit} previewUrls={previewUrls} onSaved={onSaved} onDirtyChange={onDirtyChange} />
    </main>,
  )
  const fileInput = () => result.container.querySelector<HTMLInputElement>('input[type="file"]') as HTMLInputElement
  return { user, api, previewUrls, onSaved, onDirtyChange, fileInput, ...result }
}

const tiles = () => within(screen.getByRole('list', { name: 'Fotos del complejo' })).getAllByRole('img')
const photoIdsOf = async (api: PublicProfileApi) => (await api.listPhotos()).photos.map(({ id }) => id)

describe('ProfilePhotosTab · Fotos (W2)', () => {
  it('starts empty and explains that at least 1 photo is needed', async () => {
    renderTab()

    expect(screen.getByText('Cargando fotos…')).toBeInTheDocument()
    expect(await screen.findByText('Todavía no hay fotos. Agrega al menos 1 para aparecer en la búsqueda.')).toBeInTheDocument()
    expect(screen.getByText('0 de 5 fotos')).toBeInTheDocument()
    expect(screen.getByText('Sube de 1 a 5 fotos. La primera es la portada.')).toBeInTheDocument()
    expect(screen.getByText('JPG, PNG o WEBP de hasta 5 MB.')).toBeInTheDocument()
    await expectNoA11yViolations(document.body)
  })

  it('does not save with 0 photos and says why, with the minimum and the maximum (criterion 10)', async () => {
    const api = createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(1) })
    const remove = vi.spyOn(api, 'deletePhoto')
    const { user } = renderTab({ api })

    await user.click(await screen.findByRole('button', { name: 'Quitar foto 1' }))
    expect(screen.getByRole('button', { name: 'Agregar fotos' })).toHaveFocus()
    const save = screen.getByRole('button', { name: 'Guardar fotos' })
    expect(save).toBeEnabled()
    await user.click(save)

    expect(screen.getByRole('alert')).toHaveTextContent('Tu complejo necesita al menos 1 foto. Puedes tener entre 1 y 5.')
    expect(remove).not.toHaveBeenCalled()
  })

  it('adds none of the chosen files when they do not fit in the 5 photos (criterion 10)', async () => {
    const { user, fileInput } = renderTab({ api: createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(3) }) })
    await screen.findByText('3 de 5 fotos')

    await user.upload(fileInput(), [jpegFile('1.jpg'), jpegFile('2.jpg'), jpegFile('3.jpg')])

    expect(screen.getByRole('status', { name: '' })).toHaveTextContent('Puedes tener entre 1 y 5 fotos. Elige como máximo 2.')
    expect(tiles()).toHaveLength(3)
  })

  it('disables «Agregar fotos» at 5 photos and explains it', async () => {
    renderTab({ api: createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(5) }) })

    const add = await screen.findByRole('button', { name: 'Agregar fotos' })

    expect(add).toBeDisabled()
    expect(add).toHaveAccessibleDescription('Llegaste al máximo de 5 fotos. Quita una para agregar otra.')
  })

  it.each([
    ['a file that is not JPG, PNG or WEBP by its signature', disguisedGifFile()],
    ['a file over 5 MB', jpegFile('grande.jpg', MAX_PHOTO_BYTES + 1)],
  ])('rejects %s before uploading it (criterion 11)', async (_case, file) => {
    const api = createInMemoryPublicProfileApi({ cities: [] })
    const upload = vi.spyOn(api, 'uploadPhoto')
    const { user, fileInput } = renderTab({ api })
    await screen.findByText('0 de 5 fotos')

    await user.upload(fileInput(), file)

    expect(await screen.findByText('Este archivo no se puede usar. Elige una imagen en JPG, PNG o WEBP de hasta 5 MB.')).toBeInTheDocument()
    expect(screen.queryAllByRole('img')).toHaveLength(0)
    expect(upload).not.toHaveBeenCalled()
  })

  it('shows the Spanish text of the contract when the api rejects a file on save (criterion 11)', async () => {
    const api = createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(1) })
    vi.spyOn(api, 'setCoverPhoto').mockRejectedValue(new PublicProfileApiError('PHOTO_TYPE_NOT_ALLOWED', 'signature'))
    const { user, fileInput } = renderTab({ api })
    await screen.findByText('1 de 5 fotos')

    await user.upload(fileInput(), pngFile())
    await user.click(screen.getByRole('button', { name: 'Guardar fotos' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('La foto debe ser JPG, PNG o WEBP.')
  })

  it('adds, orders and chooses the cover without publishing until «Guardar fotos»', async () => {
    const api = createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(1), newId: () => 'nueva' })
    const { user, fileInput, onSaved, onDirtyChange } = renderTab({ api })
    await screen.findByText('1 de 5 fotos')

    await user.upload(fileInput(), webpFile())
    expect(await screen.findByText('2 de 5 fotos')).toBeInTheDocument()
    expect(screen.getByText('Se agregó 1 foto sin guardar.')).toBeInTheDocument()
    expect(screen.getByText('Hay cambios sin guardar. Nada se publica hasta que guardes.')).toBeInTheDocument()
    expect(onDirtyChange).toHaveBeenLastCalledWith(true)
    expect(await photoIdsOf(api)).toEqual(['p1'])

    await user.click(screen.getByRole('button', { name: 'Usar como portada (foto 2)' }))
    expect(tiles().map((image) => image.getAttribute('src'))).toEqual(['blob:preview-1', '/api/v1/public/complex/photos/p1'])
    expect(screen.getByRole('button', { name: 'Mover después la foto 1' })).toHaveFocus()
    expect(screen.getByText('La foto es la nueva portada.')).toBeInTheDocument()
    expect(within(screen.getAllByRole('listitem')[0]).getByText('Portada')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Guardar fotos' }))

    expect(await screen.findByText('Fotos guardadas. Pueden tardar un momento en verse en la búsqueda.')).toBeInTheDocument()
    expect(await photoIdsOf(api)).toEqual(['nueva', 'p1'])
    expect(onSaved).toHaveBeenCalledOnce()
    expect(onDirtyChange).toHaveBeenLastCalledWith(false)
  })

  it('keeps the focus on the moved photo and announces its new position', async () => {
    const { user } = renderTab({ api: createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(3) }) })

    await user.click(await screen.findByRole('button', { name: 'Mover después la foto 1' }))

    expect(screen.getByRole('button', { name: 'Mover después la foto 2' })).toHaveFocus()
    expect(screen.getByText('Foto movida a la posición 2 de 3.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Mover antes la foto 1' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Mover después la foto 3' })).toBeDisabled()
  })

  it('marks a failed upload with «Reintentar» and «Quitar» and does not save while it fails', async () => {
    let failing = true
    const api = createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(1), failUploadOf: () => failing })
    const reorder = vi.spyOn(api, 'reorderPhotos')
    const { user, fileInput } = renderTab({ api })
    await screen.findByText('1 de 5 fotos')

    await user.upload(fileInput(), jpegFile())
    await user.click(screen.getByRole('button', { name: 'Guardar fotos' }))

    expect(await screen.findByText('No se pudo subir.')).toBeInTheDocument()
    expect(screen.getByRole('alert')).toHaveTextContent('Alguna foto no se pudo subir. Reinténtala o quítala para guardar.')
    expect(screen.getByRole('button', { name: 'Quitar foto 2' })).toBeEnabled()
    expect(reorder).not.toHaveBeenCalled()

    failing = false
    await user.click(screen.getByRole('button', { name: 'Reintentar foto 2' }))

    expect(await screen.findByText('Fotos guardadas. Pueden tardar un momento en verse en la búsqueda.')).toBeInTheDocument()
    expect(await photoIdsOf(api)).toHaveLength(2)
  })

  it('disables every control while saving', async () => {
    const api = createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(2) })
    let finish: () => void = () => undefined
    vi.spyOn(api, 'setCoverPhoto').mockImplementation(() => new Promise((resolve) => (finish = () => resolve({ photos: [], minPhotos: 1, maxPhotos: 5 }))))
    const { user } = renderTab({ api })

    await user.click(await screen.findByRole('button', { name: 'Mover después la foto 1' }))
    await user.click(screen.getByRole('button', { name: 'Guardar fotos' }))

    expect(screen.getByRole('button', { name: 'Guardando fotos…' })).toHaveAttribute('aria-busy', 'true')
    expect(screen.getByRole('button', { name: 'Quitar foto 1' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Agregar fotos' })).toBeDisabled()
    finish()
    await waitFor(() => expect(screen.getByRole('button', { name: 'Guardar fotos' })).not.toHaveAttribute('aria-busy'))
  })

  it('is read-only for roles that cannot edit', async () => {
    renderTab({ api: createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(2) }), canEdit: false })

    expect(await screen.findByText('Solo el propietario puede cambiar las fotos.')).toBeInTheDocument()
    expect(tiles()).toHaveLength(2)
    expect(screen.queryByRole('button')).not.toBeInTheDocument()
  })

  it('offers a retry when the photos do not load', async () => {
    const api = createInMemoryPublicProfileApi({ cities: [], photos: savedPhotos(1) })
    vi.spyOn(api, 'listPhotos').mockRejectedValueOnce(new PublicProfileApiError('NETWORK_ERROR', 'offline'))
    const { user } = renderTab({ api })

    expect(await screen.findByRole('alert')).toHaveTextContent('No pudimos cargar las fotos.')
    await user.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByText('1 de 5 fotos')).toBeInTheDocument()
  })
})

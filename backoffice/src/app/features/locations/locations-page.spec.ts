import { HttpTestingController, TestRequest } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { expectNoAxeViolations } from '../../../testing/axe';
import { TEST_API_BASE_URL, problemBody } from '../../../testing/platform-fixtures';
import { provideTestApi, settle } from '../../../testing/platform-testing';
import { City, Zone } from './locations-api';
import { LocationsPage } from './locations-page';

const CITIES_URL = `${TEST_API_BASE_URL}/locations/cities`;
const ZONES_URL = `${TEST_API_BASE_URL}/locations/zones`;

const QUITO: City = {
  id: '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d',
  name: 'Quito',
  countryCode: 'EC',
  dpaCode: '1701',
  active: true,
};
const CUENCA: City = {
  id: 'c0e1a2b3-4c5d-4e6f-8a7b-9c0d1e2f3a4b',
  name: 'Cuenca',
  countryCode: 'EC',
  dpaCode: null,
  active: false,
};
const INAQUITO: Zone = {
  id: '1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f',
  cityId: QUITO.id,
  name: 'Iñaquito',
  type: 'URBAN',
  dpaCode: null,
  active: true,
};
const CALDERON: Zone = {
  id: '7e8f9a0b-1c2d-4e3f-8a4b-5c6d7e8f9a0b',
  cityId: QUITO.id,
  name: 'Calderón',
  type: 'RURAL',
  dpaCode: '170108',
  active: false,
};
const CITIES: readonly City[] = [CUENCA, QUITO];
const ZONES: readonly Zone[] = [CALDERON, INAQUITO];

describe('LocationsPage («Ubicaciones»)', () => {
  let fixture: ComponentFixture<LocationsPage>;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideTestApi()] });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    backend.verify();
    document.body.replaceChildren();
  });

  const root = (): HTMLElement => fixture.nativeElement;
  const text = (element: Element | null | undefined) =>
    element?.textContent?.replace(/\s+/g, ' ').trim();
  const buttonNamed = (name: string, scope: ParentNode = root()) =>
    Array.from(scope.querySelectorAll('button')).find(
      (element) => (element.getAttribute('aria-label') ?? text(element)) === name,
    ) as HTMLButtonElement | undefined;
  const dialog = () => root().querySelector('[role="dialog"]') as HTMLElement | null;
  const tableRows = (table: Element | null | undefined) =>
    Array.from(table?.querySelectorAll('tbody tr') ?? []).map((row) =>
      Array.from(row.querySelectorAll('td')).map((cell) => text(cell)),
    );
  const citiesTable = () => root().querySelector('section[aria-labelledby="cities-heading"] table');
  const zonesSection = () =>
    root().querySelector('section[aria-labelledby="zones-heading"]') as HTMLElement | null;
  const controlLabelled = (label: string, scope: ParentNode = root()) => {
    const element = Array.from(scope.querySelectorAll('label')).find(
      (candidate) => text(candidate) === label,
    );
    return document.getElementById(element?.htmlFor ?? '') as
      HTMLInputElement | HTMLSelectElement | null;
  };

  function expectCities(): TestRequest {
    return backend.expectOne((request) => request.url === CITIES_URL && request.method === 'GET');
  }

  function expectZones(cityId: string): TestRequest {
    return backend.expectOne(
      (request) =>
        request.url === ZONES_URL &&
        request.method === 'GET' &&
        request.params.get('cityId') === cityId,
    );
  }

  async function render(cities: readonly City[] = CITIES): Promise<void> {
    fixture = TestBed.createComponent(LocationsPage);
    document.body.appendChild(fixture.nativeElement);
    await fixture.whenStable();
    expectCities().flush(cities);
    await settle();
  }

  async function openZonesOfQuito(zones: readonly Zone[] = ZONES): Promise<void> {
    await press('Ver zonas de Quito');
    expectZones(QUITO.id).flush(zones);
    await settle();
  }

  async function press(name: string, scope?: ParentNode): Promise<void> {
    const button = buttonNamed(name, scope);
    expect(button, `button «${name}»`).toBeDefined();
    button!.click();
    await settle();
  }

  async function type(label: string, value: string, scope: ParentNode = dialog()!): Promise<void> {
    const control = controlLabelled(label, scope)!;
    control.value = value;
    control.dispatchEvent(new Event(control instanceof HTMLSelectElement ? 'change' : 'input'));
    await settle();
  }

  it('lists every city with its DPA code and status, and offers no delete action', async () => {
    await render();

    expect(tableRows(citiesTable())).toEqual([
      ['Cuenca', '—', 'Inactiva', 'Ver zonasRenombrarActivar'],
      ['Quito', '1701', 'Activa', 'Ver zonasRenombrarDesactivar'],
    ]);
    expect(text(root())).not.toMatch(/Eliminar|Borrar/);
    await expectNoAxeViolations(root());
  });

  it('shows the empty state when the catalog has no cities', async () => {
    await render([]);

    expect(text(root())).toContain('Todavía no hay ciudades. Agrega la primera.');
    expect(buttonNamed('Agregar ciudad')?.disabled).toBe(false);
  });

  it('offers to retry when the cities cannot be loaded, with «Agregar ciudad» disabled', async () => {
    fixture = TestBed.createComponent(LocationsPage);
    await fixture.whenStable();
    expect(buttonNamed('Agregar ciudad')?.disabled).toBe(true);
    expectCities().flush(problemBody(503, 'UNEXPECTED_RESPONSE'), {
      status: 503,
      statusText: 'Unavailable',
    });
    await settle();

    expect(text(root().querySelector('[role="alert"]'))).toContain(
      'No pudimos cargar la información.',
    );
    await press('Reintentar');
    expectCities().flush(CITIES);
  });

  it('filters the cities ignoring case and accents', async () => {
    await render();

    await type('Buscar ciudad', 'QUÍ', root());
    expect(tableRows(citiesTable()).map((row) => row[0])).toEqual(['Quito']);

    await type('Buscar ciudad', 'Loja', root());
    expect(text(root())).toContain('Ninguna ciudad coincide con «Loja».');
  });

  describe('cities (criterion 19)', () => {
    it('adds a city after checking its name and DPA code', async () => {
      await render();
      await press('Agregar ciudad');

      expect(text(dialog()?.querySelector('h2'))).toBe('Agregar ciudad');
      expect(document.activeElement).toBe(controlLabelled('Nombre', dialog()!));
      await expectNoAxeViolations(root());

      await type('Código DPA', '17');
      await press('Agregar ciudad', dialog()!);
      expect(text(dialog())).toContain('Escribe el nombre.');
      expect(text(dialog())).toContain('Escribe los 4 dígitos del código DPA o déjalo vacío.');
      expect(document.activeElement).toBe(controlLabelled('Nombre', dialog()!));

      await type('Nombre', '  Loja ');
      await type('Código DPA', '1101');
      await press('Agregar ciudad', dialog()!);

      const request = backend.expectOne(
        (candidate) => candidate.url === CITIES_URL && candidate.method === 'POST',
      );
      expect(request.request.body).toEqual({ name: 'Loja', countryCode: 'EC', dpaCode: '1101' });
      request.flush({ ...QUITO, id: 'loja', name: 'Loja', dpaCode: '1101' });
      await settle();
      expectCities().flush(CITIES);
      await settle();

      expect(dialog()).toBeNull();
      expect(text(root().querySelector('[role="status"]'))).toContain(
        'Agregamos la ciudad «Loja».',
      );
    });

    it('sends no DPA code when it is left empty', async () => {
      await render();
      await press('Agregar ciudad');
      await type('Nombre', 'Loja');
      await press('Agregar ciudad', dialog()!);

      const request = backend.expectOne((candidate) => candidate.method === 'POST');
      expect(request.request.body).toEqual({ name: 'Loja', countryCode: 'EC', dpaCode: null });
      request.flush({ ...QUITO, id: 'loja', name: 'Loja', dpaCode: null });
      await settle();
      expectCities().flush(CITIES);
    });

    it('marks the name or the DPA code that is already taken', async () => {
      await render();
      await press('Agregar ciudad');
      await type('Nombre', 'quito');
      await type('Código DPA', '1701');
      await press('Agregar ciudad', dialog()!);

      backend
        .expectOne((candidate) => candidate.method === 'POST')
        .flush(problemBody(409, 'LOCATION_NAME_TAKEN'), { status: 409, statusText: 'Conflict' });
      await settle();
      expect(text(dialog())).toContain('Ya existe una ciudad o zona con ese nombre.');
      expect(document.activeElement).toBe(controlLabelled('Nombre', dialog()!));

      await type('Nombre', 'Quitumbe');
      await press('Agregar ciudad', dialog()!);
      backend
        .expectOne((candidate) => candidate.method === 'POST')
        .flush(problemBody(409, 'DPA_CODE_TAKEN'), { status: 409, statusText: 'Conflict' });
      await settle();
      expect(text(dialog())).toContain('Ese código DPA ya está asignado.');
      expect(document.activeElement).toBe(controlLabelled('Código DPA', dialog()!));
    });

    it('renames a city keeping its status, without asking for type or DPA code', async () => {
      await render();
      await press('Renombrar ciudad Quito');

      expect(text(dialog()?.querySelector('h2'))).toBe('Renombrar ciudad «Quito»');
      expect(controlLabelled('Nombre', dialog()!)?.value).toBe('Quito');
      expect(controlLabelled('Código DPA', dialog()!)).toBeNull();

      await type('Nombre', 'San Francisco de Quito');
      await press('Guardar nombre', dialog()!);
      const request = backend.expectOne(`${CITIES_URL}/${QUITO.id}`);
      expect(request.request.method).toBe('PUT');
      expect(request.request.body).toEqual({ name: 'San Francisco de Quito', active: true });
      request.flush({ ...QUITO, name: 'San Francisco de Quito' });
      await settle();
      expectCities().flush([CUENCA, { ...QUITO, name: 'San Francisco de Quito' }]);
      await settle();

      expect(text(root())).toContain('Guardamos el nombre de la ciudad «San Francisco de Quito».');
      expect(tableRows(citiesTable())[1][0]).toBe('San Francisco de Quito');
    });

    it('says the permission was revoked when the api answers CAPABILITY_REVOKED', async () => {
      await render();
      await press('Renombrar ciudad Quito');
      await press('Guardar nombre', dialog()!);

      backend
        .expectOne(`${CITIES_URL}/${QUITO.id}`)
        .flush(problemBody(403, 'CAPABILITY_REVOKED'), { status: 403, statusText: 'Forbidden' });
      await settle();

      expect(text(dialog()?.querySelector('[role="alert"]'))).toContain(
        'Ya no tienes permiso para administrar el catálogo de ubicaciones.',
      );
    });
  });

  describe('deactivation instead of deletion (criterion 20)', () => {
    it('deactivates a city after saying that complexes keep their location', async () => {
      await render();
      await press('Desactivar ciudad Quito');

      expect(text(dialog()?.querySelector('h2'))).toBe('Desactivar ciudad «Quito»');
      expect(text(dialog())).toContain('Dejará de ofrecerse, junto con sus zonas');
      expect(text(dialog())).toContain(
        'Los complejos que ya la usan conservan su ubicación. No se elimina',
      );
      expect(text(document.activeElement)).toBe('Cancelar');
      await expectNoAxeViolations(root());

      await press('Desactivar ciudad', dialog()!);
      const request = backend.expectOne(`${CITIES_URL}/${QUITO.id}`);
      expect(request.request.method).toBe('PUT');
      expect(request.request.body).toEqual({ name: 'Quito', active: false });
      request.flush({ ...QUITO, active: false });
      await settle();
      expectCities().flush([CUENCA, { ...QUITO, active: false }]);
      await settle();

      expect(text(root())).toContain('Desactivamos la ciudad «Quito».');
      expect(tableRows(citiesTable())[1]).toEqual([
        'Quito',
        '1701',
        'Inactiva',
        'Ver zonasRenombrarActivar',
      ]);
    });

    it('reactivates an inactive city', async () => {
      await render();
      await press('Activar ciudad Cuenca');

      expect(text(dialog())).toContain('Volverá a ofrecerse');
      expect(text(dialog())).not.toContain('No se elimina');
      await press('Activar ciudad', dialog()!);
      const request = backend.expectOne(`${CITIES_URL}/${CUENCA.id}`);
      expect(request.request.body).toEqual({ name: 'Cuenca', active: true });
      request.flush({ ...CUENCA, active: true });
      await settle();
      expectCities().flush(CITIES);
      await settle();

      expect(text(root())).toContain('Activamos la ciudad «Cuenca».');
    });

    it('keeps the dialog open with the error when the change fails', async () => {
      await render();
      await press('Desactivar ciudad Quito');
      await press('Desactivar ciudad', dialog()!);

      backend
        .expectOne(`${CITIES_URL}/${QUITO.id}`)
        .flush(problemBody(500, 'UNEXPECTED_RESPONSE'), { status: 500, statusText: 'Error' });
      await settle();

      expect(text(dialog()?.querySelector('[role="alert"]'))).toContain(
        'No pudimos guardar los cambios.',
      );
    });

    it('reloads the list when the city no longer exists', async () => {
      await render();
      await press('Desactivar ciudad Quito');
      await press('Desactivar ciudad', dialog()!);

      backend
        .expectOne(`${CITIES_URL}/${QUITO.id}`)
        .flush(problemBody(404, 'CITY_NOT_FOUND'), { status: 404, statusText: 'Not Found' });
      await settle();
      expectCities().flush([CUENCA]);
      await settle();

      expect(dialog()).toBeNull();
      expect(text(root().querySelector('[role="alert"]'))).toContain(
        'No encontramos esa ciudad. Actualizamos la lista',
      );
    });
  });

  describe('zones of a city', () => {
    it('shows the zones of the chosen city and moves the focus to them', async () => {
      await render();
      await openZonesOfQuito();

      const heading = zonesSection()?.querySelector('h2');
      expect(text(heading)).toBe('Zonas de Quito');
      expect(document.activeElement).toBe(heading);
      expect(root().querySelector('tr[aria-current="true"] td')?.textContent).toBe('Quito');
      expect(tableRows(zonesSection()?.querySelector('table'))).toEqual([
        ['Calderón', 'Rural', '170108', 'Inactiva', 'RenombrarActivar'],
        ['Iñaquito', 'Urbana', '—', 'Activa', 'RenombrarDesactivar'],
      ]);
      expect(text(root())).not.toMatch(/Eliminar|Borrar/);
      await expectNoAxeViolations(root());
    });

    it('says when a city has no zones and when it is inactive', async () => {
      await render();
      await press('Ver zonas de Cuenca');
      expectZones(CUENCA.id).flush([]);
      await settle();

      expect(text(zonesSection())).toContain('Esta ciudad todavía no tiene zonas.');
      expect(text(zonesSection())).toContain('Esta ciudad está inactiva');
    });

    it('adds an urban or rural zone to the city', async () => {
      await render();
      await openZonesOfQuito();
      await press('Agregar zona a Quito');

      expect(text(dialog()?.querySelector('h2'))).toBe('Agregar zona');
      expect(text(dialog())).toContain('Ciudad: Quito');
      await press('Agregar zona', dialog()!);
      expect(text(dialog())).toContain('Elige si la zona es urbana o rural.');

      await type('Nombre', 'Nayón');
      await type('Tipo', 'RURAL');
      await type('Código DPA', '170121');
      await press('Agregar zona', dialog()!);

      const request = backend.expectOne(
        (candidate) => candidate.url === ZONES_URL && candidate.method === 'POST',
      );
      expect(request.request.body).toEqual({
        cityId: QUITO.id,
        name: 'Nayón',
        type: 'RURAL',
        dpaCode: '170121',
      });
      const nayon: Zone = {
        ...CALDERON,
        id: 'nayon',
        name: 'Nayón',
        dpaCode: '170121',
        active: true,
      };
      request.flush(nayon);
      await settle();
      expectZones(QUITO.id).flush([...ZONES, nayon]);
      await settle();

      expect(text(zonesSection())).toContain('Agregamos la zona «Nayón».');
      expect(tableRows(zonesSection()?.querySelector('table'))).toHaveLength(3);
    });

    it('renames and deactivates a zone without deleting it', async () => {
      await render();
      await openZonesOfQuito();

      await press('Renombrar zona Iñaquito');
      await type('Nombre', 'Iñaquito Alto');
      await press('Guardar nombre', dialog()!);
      const rename = backend.expectOne(`${ZONES_URL}/${INAQUITO.id}`);
      expect(rename.request.body).toEqual({ name: 'Iñaquito Alto', active: true });
      rename.flush({ ...INAQUITO, name: 'Iñaquito Alto' });
      await settle();
      expectZones(QUITO.id).flush([CALDERON, { ...INAQUITO, name: 'Iñaquito Alto' }]);
      await settle();
      expect(text(zonesSection())).toContain('Guardamos el nombre de la zona «Iñaquito Alto».');

      await press('Desactivar zona Iñaquito Alto');
      expect(text(dialog())).toContain('Los complejos que ya la usan conservan su ubicación.');
      await press('Desactivar zona', dialog()!);
      const deactivate = backend.expectOne(`${ZONES_URL}/${INAQUITO.id}`);
      expect(deactivate.request.method).toBe('PUT');
      expect(deactivate.request.body).toEqual({ name: 'Iñaquito Alto', active: false });
      deactivate.flush({ ...INAQUITO, name: 'Iñaquito Alto', active: false });
      await settle();
      expectZones(QUITO.id).flush([
        CALDERON,
        { ...INAQUITO, name: 'Iñaquito Alto', active: false },
      ]);
      await settle();

      expect(text(zonesSection())).toContain('Desactivamos la zona «Iñaquito Alto».');
    });

    it('filters the zones and reloads them when another city is chosen', async () => {
      await render();
      await openZonesOfQuito();
      await type('Buscar zona', 'calde', zonesSection()!);
      expect(tableRows(zonesSection()?.querySelector('table')).map((row) => row[0])).toEqual([
        'Calderón',
      ]);

      await press('Ver zonas de Cuenca');
      expectZones(CUENCA.id).flush([]);
      await settle();
      expect(text(zonesSection()?.querySelector('h2'))).toBe('Zonas de Cuenca');
    });

    it('offers to retry when the zones cannot be loaded', async () => {
      await render();
      await press('Ver zonas de Quito');
      expectZones(QUITO.id).flush(problemBody(503, 'UNEXPECTED_RESPONSE'), {
        status: 503,
        statusText: 'Unavailable',
      });
      await settle();

      expect(buttonNamed('Agregar zona a Quito')?.disabled).toBe(true);
      await press('Reintentar', zonesSection()!);
      expectZones(QUITO.id).flush(ZONES);
    });
  });
});

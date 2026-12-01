// Browser walkthrough of the search epic against the real api (epic PLATODO-97, task PLATODO-149).
//
// Drives `app` on the subdomain of a new complex and the `backoffice` built without the development mock
// (`npm run start:api`), both through the local proxy: the owner signs in, fills «Datos y ubicación» with the city and
// zone lists of the global host (INEC catalog) and a point on the map, uploads a photo and saves; then a Kuador user
// opens «Ubicaciones» and the zones of Quito. Every screen is captured at desktop and mobile width, and the run fails
// if any api call fails at the network level (for example CORS) or answers 5xx, or if the console logs an error.
// Started by search-browser-walkthrough.sh, which prepares the data; see infra/local/e2e/README.md.
//
// Environment: APP_URL, OWNER_EMAIL, BACKOFFICE_URL, ADMIN_EMAIL, LOGIN_PASSWORD (never printed), PHOTO_FILE,
// CAPTURE_DIR. Requires the `playwright` package (resolved through NODE_PATH) and its Chromium.
const { chromium } = require('playwright');
const fs = require('node:fs');
const path = require('node:path');

const SCREENS = { desktop: { width: 1280, height: 800 }, mobile: { width: 390, height: 844 } };
const SETTLE_MS = 800;
const ANSWER_TIMEOUT_MS = 15000;
// Map tiles come from a third party (OpenStreetMap in development): their failures are not failures of the api.
const THIRD_PARTY_TILES = /tile\.openstreetmap\.org|api\.maptiler\.com/;

function required(name) {
  const value = process.env[name];
  if (!value) throw new Error(`Set ${name}`);
  return value;
}

const appUrl = required('APP_URL');
const ownerEmail = required('OWNER_EMAIL');
const backofficeUrl = required('BACKOFFICE_URL');
const adminEmail = required('ADMIN_EMAIL');
const password = required('LOGIN_PASSWORD');
const photoFile = required('PHOTO_FILE');
const captureDir = required('CAPTURE_DIR');

const steps = [];
const problems = [];
// The wrong password step answers 401 on purpose; the browser logs it as a failed resource.
const EXPECTED_SIGN_IN_REJECTION = /401 \(Unauthorized\)/;

async function capture(page, name) {
  await page.waitForLoadState('networkidle');
  await page.waitForTimeout(SETTLE_MS);
  for (const [screen, size] of Object.entries(SCREENS)) {
    await page.setViewportSize(size);
    await page.waitForTimeout(SETTLE_MS);
    await page.screenshot({ path: path.join(captureDir, `${screen === 'desktop' ? 'escritorio' : 'movil'}-${name}.png`), fullPage: true });
  }
  await page.setViewportSize(SCREENS.desktop);
}

async function step(description, action) {
  try {
    await action();
    steps.push({ description, result: 'OK' });
  } catch (error) {
    steps.push({ description, result: `FALLA: ${error.message.split('\n')[0]}` });
  }
}

function watchApi(page) {
  page.on('requestfailed', (request) => {
    if (request.url().includes('/api/')) problems.push(`network ${request.method()} ${request.url()}: ${request.failure()?.errorText}`);
  });
  page.on('response', (response) => {
    if (response.url().includes('/api/') && response.status() >= 500) problems.push(`${response.status()} ${response.url()}`);
  });
  page.on('console', (message) => {
    const expected = EXPECTED_SIGN_IN_REJECTION.test(message.text()) && message.location().url?.includes('/auth/staff/login');
    if (message.type() === 'error' && !expected && !THIRD_PARTY_TILES.test(message.location().url ?? '')) {
      problems.push(`console: ${message.text()}`);
    }
  });
}

async function walkApp(browser) {
  const page = await browser.newPage({ viewport: SCREENS.desktop });
  watchApi(page);

  await step('app · inicio del complejo sin sesión', async () => {
    await page.goto(appUrl);
    await page.getByRole('link', { name: 'Iniciar sesión' }).waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await capture(page, 'app-1-inicio');
  });
  await step('app · «Perfil público» pide iniciar sesión en su dirección', async () => {
    await page.goto(`${appUrl}/public-profile`);
    await page.getByRole('heading', { name: 'Iniciar sesión' }).waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await capture(page, 'app-2-iniciar-sesion');
  });
  await step('app · credenciales incorrectas', async () => {
    await page.getByLabel('Correo').fill(ownerEmail);
    await page.getByLabel('Contraseña').fill('contraseña-incorrecta');
    await page.getByRole('button', { name: 'Iniciar sesión' }).click();
    await page.getByText('El correo o la contraseña no son correctos.').waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await capture(page, 'app-3-credenciales-incorrectas');
  });
  await step('app · el propietario entra y ve qué le falta al perfil (CA9)', async () => {
    await page.getByLabel('Contraseña').fill(password);
    await page.getByRole('button', { name: 'Iniciar sesión' }).click();
    await page.getByText('Tu complejo todavía no aparece en la búsqueda.').waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await capture(page, 'app-4-perfil-incompleto');
  });
  await step('app · guarda datos, ciudad y zona del catálogo del INEC y el punto (CA8)', async () => {
    await page.getByLabel('Dirección exacta').fill('Av. Amazonas N34-120 y Av. Atahualpa');
    await page.getByLabel('Ciudad').selectOption({ label: 'Quito' });
    await page.getByLabel('Zona').selectOption({ label: 'Iñaquito' });
    await page.getByRole('button', { name: 'Colocar en el centro del mapa' }).click();
    await page.getByRole('button', { name: 'Guardar cambios' }).click();
    await page.getByText('Cambios guardados. Pueden tardar un momento en verse en la búsqueda.').waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await capture(page, 'app-5-datos-guardados');
  });
  await step('app · sube la primera foto y el complejo queda visible (CA9, CA10)', async () => {
    await page.getByRole('tab', { name: 'Fotos' }).click();
    await page.locator('input[type="file"]').setInputFiles(photoFile);
    await page.getByRole('button', { name: 'Guardar fotos' }).click();
    await page.getByText('Fotos guardadas. Pueden tardar un momento en verse en la búsqueda.').waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await page.getByText('Tu complejo aparece en la búsqueda.').waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await capture(page, 'app-6-fotos-guardadas');
  });
  await step('app · cerrar sesión vuelve al inicio', async () => {
    await page.getByRole('button', { name: 'Cerrar sesión' }).click();
    await page.getByRole('link', { name: 'Iniciar sesión' }).waitFor({ timeout: ANSWER_TIMEOUT_MS });
  });
  await page.close();
}

async function walkBackoffice(browser) {
  const page = await browser.newPage({ viewport: SCREENS.desktop });
  watchApi(page);

  await step('backoffice · inicio de sesión de Kuador', async () => {
    await page.goto(`${backofficeUrl}/login`);
    await page.getByLabel('Correo').fill(adminEmail);
    await page.getByLabel('Contraseña').fill(password);
    await page.getByRole('button', { name: 'Iniciar sesión' }).click();
    await page.waitForURL((url) => !url.pathname.endsWith('/login'), { timeout: ANSWER_TIMEOUT_MS });
  });
  await step('backoffice · «Ubicaciones» con el catálogo real (CA19)', async () => {
    await page.goto(`${backofficeUrl}/locations`);
    await page.getByLabel('Buscar ciudad').fill('Quito');
    await page.getByRole('cell', { name: 'Quito', exact: true }).waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await capture(page, 'backoffice-1-ciudades');
  });
  await step('backoffice · zonas de Quito, urbanas y rurales (CA19, CA20)', async () => {
    await page.getByRole('button', { name: 'Ver zonas de Quito', exact: true }).click();
    await page.getByLabel('Buscar zona').fill('Iñaquito');
    await page.getByRole('cell', { name: 'Iñaquito', exact: true }).waitFor({ timeout: ANSWER_TIMEOUT_MS });
    await capture(page, 'backoffice-2-zonas-quito');
  });
  await page.close();
}

(async () => {
  fs.mkdirSync(captureDir, { recursive: true });
  const browser = await chromium.launch();
  try {
    await walkApp(browser);
    await walkBackoffice(browser);
  } finally {
    await browser.close();
  }

  console.log('| # | Paso | Resultado |');
  console.log('|---|---|---|');
  steps.forEach(({ description, result }, index) => console.log(`| ${index + 1} | ${description} | ${result} |`));
  console.log();
  console.log(problems.length ? `Problemas de red o de consola:\n${problems.map((p) => `- ${p}`).join('\n')}` : 'Sin errores de red, CORS, 5xx ni de consola.');
  const failed = steps.some(({ result }) => result !== 'OK') || problems.length > 0;
  process.exit(failed ? 1 : 0);
})();

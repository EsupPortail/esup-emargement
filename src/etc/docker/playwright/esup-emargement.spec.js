const { randomUUID } = require('node:crypto');
const { test, expect } = require('@playwright/test');

const PASSWORD = 'pass';
const ADMIN_USERNAME = 'admin';
const USERNAME = 'joe';
// Un nouveau processus Playwright utilise son propre contexte, y compris lors d'une relance.
const CONTEXT_KEY = `testplaywright${randomUUID().replaceAll('-', '').slice(0, 12)}`;
const SITE_NAME = 'sitePlaywright';
const LOCATION_NAME = 'lieuPlaywright';
const SESSION_NAME = 'sessionPlaywright';
const JACK = 'jack@example.org';
const WILLIAM = 'william@example.org';
const AVERELL = 'averell@example.org';
const MA = 'ma@example.org';
const LUCKY = 'lucky@example.org';

// Variables partagées entre les tests (mode serial)
let sessionId;
let sessionLocationId;

async function loginWithCas(page, username, baseURL) {
  await page.goto('/login');
  await expect(page.locator('#username')).toBeVisible();
  await page.locator('#username').fill(username);
  await page.locator('#password').fill(PASSWORD);
  await page.locator('[name="submitBtn"]').click();
  await expect(page).toHaveURL((url) =>
    url.origin === new URL(baseURL).origin && !url.pathname.startsWith('/login')
  );
}

async function logout(page) {
  await page.getByRole('link', { name: 'Déconnexion' }).click();
  await page.goto('/login');
  await expect(page.locator('#username')).toBeVisible();
}

async function createContext(page) {
  await page.goto('/all/superadmin/context?form');
  await page.locator('input[name="key"]').fill(CONTEXT_KEY);
  await page.locator('input[name="title"]').fill(CONTEXT_KEY);
  await page.locator('textarea[name="commentaire"]').fill('Contexte Playwright');
  await page.locator('input[type="checkbox"][name="isActif"]').check();
  await page.locator('input[type="submit"][value="Valider"]').click();
  await expect(page.locator('table tbody tr', { hasText: CONTEXT_KEY }).first().locator('td').first()).toHaveText(CONTEXT_KEY);
}

async function createContextAdmin(page) {
  await page.goto('/all/superadmin/admins?form');
  await page.locator('input[name="eppn"]').fill('joe@example.org');
  await page.locator('select[name="userRole"]').selectOption('ADMIN');
  await page.locator('select[name="context.key"]').selectOption(CONTEXT_KEY, { force: true });
  await page.locator('input[type="submit"][value="Valider"]').click();
  await expect(page.locator('table tbody tr', { hasText: 'joe@example.org' }).first().locator('td').first()).toHaveText('joe@example.org');
}

async function unactivateAde(page) {
  await page.goto(`/${CONTEXT_KEY}/admin/appliConfig?cat=ADE`);
  // désactivation d'ADE
  await page.locator('table tbody tr').filter({ hasText: 'ADE_ENABLED' }).first().locator('td.center .dropdown-toggle').click();
  await page.locator('table tbody tr').filter({ hasText: 'ADE_ENABLED' }).first().locator('td.center a.dropdown-item', { hasText: 'Modifier' }).click();
  await page.locator('#boolFalse').check();
  await page.locator('input[type="submit"][value="Valider"]').click();
}

async function createCampus(page) {
  await page.goto(`/${CONTEXT_KEY}/admin/campus?form`);
  await page.locator('input[name="site"]').fill(SITE_NAME);
  await page.locator('textarea[name="description"]').fill('Site Playwright');
  await page.locator('input[type="submit"][value="Valider"]').click();
  await expect(page.locator('table tbody tr', { hasText: SITE_NAME }).first().locator('td').first()).toHaveText(SITE_NAME);
}

async function createLocation(page) {
  await page.goto(`/${CONTEXT_KEY}/admin/location?form`);
  await page.locator('input[name="nom"]').fill(LOCATION_NAME);
  await page.locator('textarea[name="adresse"]').fill('Adresse Playwright');
  await page.locator('input[name="capacite"]').fill('10');
  await page.locator('select[name="campus"]').selectOption({ label: SITE_NAME }, { force: true });
  await page.locator('input[type="submit"][value="Valider"]').click();
  await expect(page.locator('table tbody tr', { hasText: LOCATION_NAME }).first().locator('td').first()).toHaveText(LOCATION_NAME);
}

async function createSupervisorUser(page, eppn) {
  await page.goto(`/${CONTEXT_KEY}/admin/userApp?form`);
  await page.locator('#eppn').evaluate((el, value) => {
    el.value = value;
  }, eppn);
  await page.locator('input[name="speciality"]').fill('Playwright');
  await page.locator('select[name="userRole"]').selectOption('SUPERVISOR');
  await page.locator('input[type="submit"][value="Valider"]').click();
  await expect(page.locator('#userAppPage table tbody tr', { hasText: eppn }).first().locator('td').first()).toHaveText(eppn);
}

async function createSession(page) {
  await page.goto(`/${CONTEXT_KEY}/manager/sessionEpreuve?form`);
  await page.locator('select[name="typeSession"]').selectOption({ index: 1 });
  await page.locator('select[name="campus"]').selectOption({ label: SITE_NAME });
  await page.locator('input[name="nomSessionEpreuve"]').fill(SESSION_NAME);
  // Le serveur et Playwright utilisent le même fuseau horaire dans Compose.
  const today = new Date();
  const date = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
  await page.locator('input[name="strDateExamen"]').fill(date);
  await page.locator('input[name="heureEpreuve"]').fill('09:00');
  await page.locator('input[name="finEpreuve"]').fill('11:00');
  await page.locator('input[type="submit"][value="Valider"]').click();
  await expect(page.locator('#tableSessionEpreuve tbody tr', { hasText: SESSION_NAME }).first().locator('td').nth(2)).toHaveText(SESSION_NAME);
}

async function addTagCheck(page, sessionId, eppn) {
  await page.goto(`/${CONTEXT_KEY}/manager/tagCheck?form&sessionEpreuve=${sessionId}`);
  await page.locator('select[name="sessionEpreuve"]').selectOption(sessionId);
  await page.locator('#searchString').fill(eppn);
  await page.locator('#eppn').evaluate((el, value) => {
    el.value = value;
  }, eppn);
  await page.locator('input[type="submit"][value="Valider"]').click();
}

async function getRowIdByText(page, tableSelector, rowText) {
  const row = page.locator(`${tableSelector} tbody tr`, { hasText: rowText }).first();
  await expect(row).toBeVisible();
  return await row.getAttribute('id');
}

async function addSessionLocation(page, sessionId) {
  await page.goto(`/${CONTEXT_KEY}/manager/sessionLocation?form&sessionEpreuve=${sessionId}`);
  await page.locator('select[name="sessionEpreuve"]').selectOption(sessionId);
  await page.locator('select[name="location"]').selectOption({ label: `${LOCATION_NAME} (10 max)` });
  await expect(page.locator('#capacite')).toHaveValue('10');
  await page.locator('input[name="priorite"]').fill('1');
  await page.locator('input[type="submit"][value="Valider"]').click();
  await page.waitForURL(`**/${CONTEXT_KEY}/manager/sessionLocation/sessionEpreuve/${sessionId}`);
  await expect(page.locator('table tbody tr', { hasText: LOCATION_NAME }).first()).toBeVisible();
}

async function addTagCheckers(page, sessionId, sessionLocationId, userIds) {
  await page.goto(`/${CONTEXT_KEY}/manager/tagChecker?form&sessionEpreuve=${sessionId}`);
  await page.locator('select[name="sessionEpreuve"]').selectOption(sessionId);
  await page.locator('select[name="sessionLocation"]').selectOption(sessionLocationId);
  const usersSelect = page.locator('select#my-select[name="users"]');
  await usersSelect.selectOption(userIds, { force: true });
  await expect(usersSelect).toHaveValues(userIds);
  await page.locator('input[type="submit"][value="Valider"]').click();
}

async function getSessionLocationId(page, sessionId) {
  await page.goto(`/${CONTEXT_KEY}/manager/sessionLocation/sessionEpreuve/${sessionId}`);
  const row = page.locator('table tbody tr', { hasText: LOCATION_NAME }).first();
  await expect(row).toBeVisible();
  const href = await row.locator('a').first().getAttribute('href');
  // href = /{ctx}/manager/sessionLocation/{id}
  return href.split('/').pop();
}

function personRow(page, eppn) {
  return page.locator('#table-container table tbody tr', { hasText: eppn }).first();
}

async function setPersonStatus(page, field, value) {
  await page.locator(`input[type="radio"][name="${field}"][value="${value}"]`).check();
}

async function applyPersonFilter(page, filterId) {
  const [response] = await Promise.all([
    page.waitForResponse((r) => new URL(r.url()).pathname === `/${CONTEXT_KEY}/manager/person`
      && r.request().headers()['hx-request'] === 'true'),
    page.locator(`#${filterId}`).check(),
  ]);
  expect(response.status()).toBe(200);
  const filterName = await page.locator(`#${filterId}`).getAttribute('name');
  await expect(page).toHaveURL((url) => url.searchParams.get(filterName) === 'true');
}

async function executeRepartition(page, sessionId) {
  await page.goto(`/${CONTEXT_KEY}/manager/sessionEpreuve/executeRepartition/${sessionId}`);
  await page.waitForURL(`**/${CONTEXT_KEY}/manager/sessionEpreuve/repartition/${sessionId}`);
}

test.describe.configure({ mode: 'serial' });

test('Créer un contexte Playwright complet', async ({ page, baseURL }) => {
  test.setTimeout(180000);
  await loginWithCas(page, ADMIN_USERNAME, baseURL);

  await createContext(page);
  await createContextAdmin(page);

  await logout(page);

  await loginWithCas(page, USERNAME, baseURL);
  await page.goto(`/${CONTEXT_KEY}/dashboard`);

  const availableContexts = await page.locator('#selectContext option').evaluateAll((options) =>
    options.map((option) => option.textContent ? option.textContent.trim() : '')
  );
  expect(availableContexts).toContain(CONTEXT_KEY);
  expect(availableContexts).not.toContain('ALL');
  expect(availableContexts).not.toContain('all');

  await unactivateAde(page);

  await page.goto(`/${CONTEXT_KEY}/admin/campus`);
  await createCampus(page);
  await createLocation(page);
  await createSupervisorUser(page, JACK);
  await createSupervisorUser(page, WILLIAM);

  await createSession(page);
  sessionId = await getRowIdByText(page, '#tableSessionEpreuve', SESSION_NAME);

  await addSessionLocation(page, sessionId);
  sessionLocationId = await getSessionLocationId(page, sessionId);

  await addTagCheck(page, sessionId, AVERELL);
  await addTagCheck(page, sessionId, MA);
  await page.goto(`/${CONTEXT_KEY}/manager/sessionEpreuve`);
  const sessionRow = page.locator(`#tableSessionEpreuve tbody tr[id="${sessionId}"]`);
  await expect(sessionRow.locator('a[href*="/manager/tagCheck/sessionEpreuve/"]')).toHaveText('2');

  // Répartition des participants dans les salles (nécessaire pour l'émargement NFC et par clic)
  await executeRepartition(page, sessionId);

  await page.goto(`/${CONTEXT_KEY}/admin/userApp`);
  const jackId = await getRowIdByText(page, '#userAppPage table', JACK);
  const williamId = await getRowIdByText(page, '#userAppPage table', WILLIAM);
  await addTagCheckers(page, sessionId, sessionLocationId, [jackId, williamId]);

  await page.goto(`/${CONTEXT_KEY}/manager/sessionEpreuve`);
  await expect(sessionRow.locator('a[href*="/manager/tagChecker/sessionEpreuve/"]')).toHaveText('2');
});

test('Émargement par clic du surveillant WILLIAM pour Ma Dalton', async ({ page, baseURL }) => {
  await loginWithCas(page, 'william', baseURL);
  await page.goto(`/${CONTEXT_KEY}/supervisor/presence?sessionEpreuve=${sessionId}&location=${sessionLocationId}`);

  // Cocher la case de présence pour Ma Dalton
  const maCheckbox = page.locator(`input.presenceCheck[value="${MA},${sessionLocationId}"]`);
  await expect(maCheckbox).toBeVisible();
  await expect(maCheckbox).not.toBeChecked();

  // Clic sur la case et attente de la réponse AJAX updatePresents
  const [response] = await Promise.all([
    page.waitForResponse((r) => r.url().includes('/updatePresents')),
    maCheckbox.click(),
  ]);
  expect(response.status()).toBe(200);

  // Rechargement de la page pour vérification persistante
  await page.reload();

  // Après émargement, la case reste cochée.
  const maCheckedInput = page.locator(`input.presenceCheck[value="${MA},${sessionLocationId}"]`);
  await expect(maCheckedInput).toBeChecked();

  // La ligne de Ma Dalton doit être verte (table-success = présent)
  const maDaltonRow = page.locator('#tablePresence tbody tr').filter({ has: maCheckedInput });
  await expect(maDaltonRow).toHaveClass(/\btable-success\b/);
});

test('Création d’une personne avec statuts forcés depuis le formulaire', async ({ page, baseURL }) => {
  await loginWithCas(page, USERNAME, baseURL);
  const personPath = `/${CONTEXT_KEY}/manager/person`;
  await page.goto(personPath);
  await page.locator(`a[href="${personPath}?form"]`).click();
  await expect(page.getByRole('heading', { name: 'Ajouter un individu' })).toBeVisible();

  await page.getByLabel('Eppn', { exact: true }).fill(LUCKY);
  await page.getByLabel("Numéro d'identifiant").fill('99990001');
  await expect(page.locator('input[name="lockSyncAde"][value="true"]')).toBeChecked();
  for (const field of ['isBoursier', 'hasTierTempory', 'isRSE']) {
    await expect(page.locator(`input[name="${field}"][value="true"]`)).toBeDisabled();
  }

  await setPersonStatus(page, 'lockSyncAde', 'false');
  await setPersonStatus(page, 'isBoursier', 'true');
  await setPersonStatus(page, 'hasTierTempory', 'true');
  await setPersonStatus(page, 'isRSE', 'false');
  await page.getByRole('button', { name: 'Valider', exact: true }).click();
  await expect(page).toHaveURL(new URL(personPath, baseURL).href);

  const row = personRow(page, LUCKY);
  await expect(row).toBeVisible();
  await expect(row.locator('span.badge[title="Boursier"]')).toBeVisible();
  await expect(row.locator('span.badge[title="Tiers temps"]')).toBeVisible();
  await expect(row.locator('span.badge[title="Aménagement RSE"]')).toHaveCount(0);
  await expect(row.locator('span.badge[title="Synchronisation ADE inactive"]')).toHaveText('Non');
});

test('Filtres et modification des statuts d’une personne, puis suppression', async ({ page, baseURL }) => {
  await loginWithCas(page, USERNAME, baseURL);
  await page.goto(`/${CONTEXT_KEY}/manager/person?search=lucky`);
  await expect(personRow(page, LUCKY)).toBeVisible();

  // Boursier : la personne reste listée ; boursier + RSE : elle disparaît
  await applyPersonFilter(page, 'filterBoursier');
  await expect(personRow(page, LUCKY)).toBeVisible();
  await applyPersonFilter(page, 'filterRse');
  await expect(personRow(page, LUCKY)).toHaveCount(0);

  // Passage en RSE, non boursier
  await page.goto(`/${CONTEXT_KEY}/manager/person?search=lucky`);
  const personToEdit = personRow(page, LUCKY);
  await personToEdit.locator('.dropdown-toggle').click();
  await personToEdit.getByRole('link', { name: 'Modifier', exact: true }).click();
  await expect(page.locator('input[name="lockSyncAde"][value="false"]')).toBeChecked();
  await setPersonStatus(page, 'lockSyncAde', 'true');
  for (const field of ['isBoursier', 'hasTierTempory', 'isRSE']) {
    await expect(page.locator(`input[name="${field}"][value="true"]`)).toBeDisabled();
  }
  await setPersonStatus(page, 'lockSyncAde', 'false');
  await expect(page.locator('input[name="isBoursier"][value="true"]')).toBeEnabled();
  await setPersonStatus(page, 'isBoursier', 'false');
  await setPersonStatus(page, 'isRSE', 'true');
  await page.locator('input[type="submit"][value="Valider"]').click();
  await page.waitForURL(`**/${CONTEXT_KEY}/manager/person`);

  await page.goto(`/${CONTEXT_KEY}/manager/person?search=lucky&rse=true`);
  const row = personRow(page, LUCKY);
  await expect(row.locator('span.badge[title="Aménagement RSE"]')).toBeVisible();
  await expect(row.locator('span.badge[title="Tiers temps"]')).toBeVisible();
  await expect(row.locator('span.badge[title="Boursier"]')).toHaveCount(0);

  await page.goto(`/${CONTEXT_KEY}/manager/person?search=lucky&boursier=true`);
  await expect(personRow(page, LUCKY)).toHaveCount(0);

  // Suppression via la modale de confirmation
  await page.goto(`/${CONTEXT_KEY}/manager/person?search=lucky`);
  const personToDelete = personRow(page, LUCKY);
  await personToDelete.locator('.dropdown-toggle').click();
  await personToDelete.getByRole('link', { name: 'Supprimer', exact: true }).click();
  const modal = personToDelete.locator('.modal');
  await expect(modal).toBeVisible();
  await modal.locator('button[type="submit"]').click();
  await page.waitForURL(`**/${CONTEXT_KEY}/manager/person`);

  await page.goto(`/${CONTEXT_KEY}/manager/person?search=lucky`);
  await expect(personRow(page, LUCKY)).toHaveCount(0);
});

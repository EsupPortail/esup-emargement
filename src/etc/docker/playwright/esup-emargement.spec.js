const { randomUUID } = require('node:crypto');
const { test, expect } = require('@playwright/test');

const PASSWORD = 'pass';
const ADMIN_USERNAME = 'admin';
const USERNAME = 'joe';
// Un nouveau processus Playwright utilise son propre contexte, y compris lors d'une relance.
const CONTEXT_KEY = `testplaywright${randomUUID().replaceAll('-', '').slice(0, 12)}`;
const OTHER_CONTEXT_KEY = `${CONTEXT_KEY}other`;
const SITE_NAME = 'sitePlaywright';
const LOCATION_NAME = 'lieuPlaywright';
const SESSION_NAME = 'sessionPlaywright';
const JACK = 'jack@example.org';
const WILLIAM = 'william@example.org';
const AVERELL = 'averell@example.org';
const MA = 'ma@example.org';
const LUCKY = 'lucky@example.org';
const TAG_TRANSFERT_LIBELLE = 'transfertPlaywright';
const TAG_TRANSFERT_LIBELLE_MODIFIE = 'transfertPlaywrightModifie';
const TAG_TRANSFERT_A_SUPPRIMER = 'transfertPlaywrightASupprimer';

// Variables partagées entre les tests (mode serial)
let sessionDate;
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

async function createContext(page, contextKey) {
  await page.goto('/all/superadmin/context?form');
  await page.locator('input[name="key"]').fill(contextKey);
  await page.locator('input[name="title"]').fill(contextKey);
  await page.locator('textarea[name="commentaire"]').fill('Contexte Playwright');
  await page.locator('input[type="checkbox"][name="isActif"]').check();
  await page.locator('input[type="submit"][value="Valider"]').click();
  await expect(page.locator('table tbody tr', { hasText: contextKey }).first().locator('td').first()).toHaveText(contextKey);
}

async function createContextAdmin(page, contextKey) {
  await page.goto('/all/superadmin/admins?form');
  await page.locator('input[name="eppn"]').fill('joe@example.org');
  await page.locator('select[name="userRole"]').selectOption('ADMIN');
  await page.locator('select[name="context.key"]').selectOption(contextKey, { force: true });
  await page.locator('input[type="submit"][value="Valider"]').click();
  await expect(page.locator('table tbody tr', { hasText: 'joe@example.org' }).first().locator('td').first()).toHaveText('joe@example.org');
}

async function setBooleanConfig(page, category, key, value, contextKey = CONTEXT_KEY) {
  await page.goto(`/${contextKey}/admin/appliConfig?cat=${category}`);
  const row = page.getByRole('row').filter({ has: page.getByRole('cell', { name: key, exact: true }) });
  await row.locator('.dropdown-toggle').click();
  await row.getByRole('link', { name: 'Modifier', exact: true }).click();
  await page.locator(value ? '#boolTrue' : '#boolFalse').check();
  await page.getByRole('button', { name: 'Valider', exact: true }).click();
}

function tagTransfertRow(page, libelle) {
  return page.locator('table tbody tr').filter({ has: page.locator('td:first-child', { hasText: new RegExp(`^${libelle}$`) }) });
}

async function createTagTransfert(page, libelle, code, manual) {
  await page.goto(`/${CONTEXT_KEY}/admin/tagTransfert`);
  await page.locator('a[title="Ajouter un service de transfert"]').click();
  await page.locator('input[name="libelleTag"]').fill(libelle);
  await page.locator('input[name="codeTag"]').fill(code);
  await page.locator('#manual').setChecked(manual);
  await page.locator('input[type="submit"][value="Valider"]').click();
  await page.waitForURL(`**/${CONTEXT_KEY}/admin/tagTransfert`);
  await expect(tagTransfertRow(page, libelle)).toHaveCount(1);
}

async function openTransfertModal(page, eppns) {
  for (const eppn of eppns) {
    await page.locator('table.assiduite tbody tr', { hasText: eppn }).locator('input.checkboxes').check();
  }
  await page.locator('a[data-bs-target="#transfertAssiduiteModal"]').click();
  const modal = page.locator('#transfertAssiduiteModal');
  await expect(modal).toBeVisible();
  return modal;
}

function transfertCell(page, eppn) {
  return page.locator('table.assiduite tbody tr', { hasText: eppn }).locator('td').last();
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

async function createContextUser(page, contextKey, eppn, role) {
  await page.goto(`/${contextKey}/admin/userApp?form`);
  await page.locator('#eppn').evaluate((el, value) => {
    el.value = value;
  }, eppn);
  await page.locator('input[name="speciality"]').fill('Playwright');
  await page.locator('select[name="userRole"]').selectOption(role);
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
  sessionDate = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
  await page.locator('input[name="strDateExamen"]').fill(sessionDate);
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

  await createContext(page, CONTEXT_KEY);
  await createContextAdmin(page, CONTEXT_KEY);
  await createContext(page, OTHER_CONTEXT_KEY);
  await createContextAdmin(page, OTHER_CONTEXT_KEY);

  await logout(page);

  await loginWithCas(page, USERNAME, baseURL);
  await page.goto(`/${CONTEXT_KEY}/dashboard`);

  const availableContexts = await page.locator('#selectContext option').evaluateAll((options) =>
    options.map((option) => option.textContent ? option.textContent.trim() : '')
  );
  expect(availableContexts).toContain(CONTEXT_KEY);
  expect(availableContexts).not.toContain('ALL');
  expect(availableContexts).not.toContain('all');

  await setBooleanConfig(page, 'ADE', 'ADE_ENABLED', false);
  await setBooleanConfig(page, 'ADE', 'ADE_ENABLED', false, OTHER_CONTEXT_KEY);

  await page.goto(`/${CONTEXT_KEY}/admin/campus`);
  await createCampus(page);
  await createLocation(page);
  await createContextUser(page, CONTEXT_KEY, JACK, 'SUPERVISOR');
  await createContextUser(page, CONTEXT_KEY, WILLIAM, 'SUPERVISOR');
  await createContextUser(page, OTHER_CONTEXT_KEY, JACK, 'MANAGER');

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
  const williamId = await getRowIdByText(page, '#userAppPage table', WILLIAM);
  await addTagCheckers(page, sessionId, sessionLocationId, [williamId]);

  await page.goto(`/${CONTEXT_KEY}/manager/sessionEpreuve`);
  await expect(sessionRow.locator('a[href*="/manager/tagChecker/sessionEpreuve/"]')).toHaveText('1');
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

test('Les accès à la session dépendent du rôle dans chaque contexte', async ({ page, baseURL }) => {
  const sessionPath = `/${CONTEXT_KEY}/manager/sessionEpreuve/${sessionId}`;

  await loginWithCas(page, USERNAME, baseURL);
  await page.goto(sessionPath);
  const sessionName = page.getByRole('definition').and(page.getByText(SESSION_NAME, { exact: true }));
  await expect(sessionName).toBeVisible();

  await logout(page);
  await loginWithCas(page, 'jack', baseURL);

  // Jack est surveillant dans ce contexte, sans affectation à la salle de William.
  await page.goto(`/${CONTEXT_KEY}/supervisor/presence`);
  const noSessionMessage = page.getByText('Aucune session', { exact: true }).filter({ visible: true });
  await expect(noSessionMessage).toBeVisible();
  await expect(page.locator('input.presenceCheck')).toHaveCount(0);

  const otherSessions = await page.goto(`/${OTHER_CONTEXT_KEY}/manager/sessionEpreuve`);
  expect(otherSessions.status()).toBe(200);
  const otherSessionTable = page.locator('#tableSessionEpreuve');
  await expect(otherSessionTable).toBeVisible();
  await expect(otherSessionTable.getByText(SESSION_NAME, { exact: true })).toHaveCount(0);

  // Son rôle de gestionnaire dans le second contexte ne s’applique pas au premier.
  const deniedSession = await page.goto(sessionPath);
  expect(deniedSession.status()).toBe(403);
  await expect(sessionName).toHaveCount(0);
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

async function createAbsenceReason(page, motif, statut, etudiantVisible) {
  await page.goto(`/${CONTEXT_KEY}/manager/motifAbsence?form`);
  await page.getByLabel('Type', { exact: true }).selectOption('ABSENCE');
  await page.getByLabel('Statut', { exact: true }).selectOption(statut);
  await page.getByLabel('Libellé', { exact: true }).fill(motif);
  await page.locator('#isActif').check();
  await page.locator('#isTagCheckerVisible').setChecked(!etudiantVisible);
  await page.locator('#isEtudiantVisible').setChecked(etudiantVisible);
  await page.getByRole('button', { name: 'Valider', exact: true }).click();
  await expect(page.getByRole('cell', { name: motif, exact: true })).toBeVisible();
}

test('Un étudiant justifie une absence injustifiée et voit la validation du gestionnaire', async ({ page, baseURL }) => {
  test.setTimeout(90000);
  // La colonne du motif est masquée à 1530 px ou moins dans l’historique.
  await page.setViewportSize({ width: 1600, height: 1484 });
  const motif = 'Justificatif Playwright';
  const unjustifiedMotif = 'Absence injustifiée Playwright';
  const commentaire = 'Déclaration Playwright pour Averell Dalton';
  const studentSpace = `/${CONTEXT_KEY}/user`;
  const declarations = `/${CONTEXT_KEY}/manager/absence/declarations`;

  await loginWithCas(page, USERNAME, baseURL);
  await setBooleanConfig(page, 'ABSENCE', 'ABSENCEETUDIANT_ENABLED', true);
  await setBooleanConfig(page, 'ABSENCE', 'ABSENCEETUDIANT_NOTIF_GESTIONNAIRE', false);
  await createAbsenceReason(page, unjustifiedMotif, 'INJUSTIFIE', false);
  await createAbsenceReason(page, motif, 'JUSTIFIE', true);

  await logout(page);
  await loginWithCas(page, 'william', baseURL);
  await page.goto(`/${CONTEXT_KEY}/supervisor/presence?sessionEpreuve=${sessionId}&location=${sessionLocationId}`);
  const participant = page.locator('#tablePresence tbody tr').filter({
    has: page.locator(`[data-whatever^="${AVERELL}//"]`),
  });
  await participant.locator('.dropdown-toggle').click();
  await participant.getByRole('link', { name: 'Ajouter une absence' }).click();
  const absenceModal = page.locator('#absenceTagCheckModal');
  await expect(absenceModal.locator('#motifAbsence')).toBeVisible();
  await absenceModal.locator('#motifAbsence').selectOption({ label: `${unjustifiedMotif} [ABSENCE - INJUSTIFIE]` });
  await absenceModal.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(participant.getByText(unjustifiedMotif, { exact: true })).toBeVisible();

  await logout(page);
  await loginWithCas(page, 'averell', baseURL);
  await page.goto(studentSpace);
  await page.getByRole('link', { name: 'Historique', exact: true }).click();
  const sessionRow = page.locator(`tr[id="${sessionId}"]`);
  await expect(sessionRow.getByText(unjustifiedMotif, { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Déclarer une absence' }).click();
  const form = page.locator('#modalDeclareAbsence');
  await form.getByLabel('Motif', { exact: true }).selectOption({ label: motif });
  await form.getByLabel('Du', { exact: true }).fill(sessionDate);
  await form.getByLabel('Au (inclus)', { exact: true }).fill(sessionDate);
  await form.getByLabel('Commentaire', { exact: true }).fill(commentaire);
  // Image PNG d’un pixel utilisée comme justificatif.
  await form.getByLabel('Justificatif', { exact: true }).setInputFiles({
    name: 'justificatif.png',
    mimeType: 'image/png',
    buffer: Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jR1sAAAAASUVORK5CYII=', 'base64'),
  });
  await form.getByRole('button', { name: 'Envoyer', exact: true }).click();
  const studentDeclaration = page.getByRole('row').filter({
    has: page.getByRole('cell', { name: motif, exact: true }),
  });
  await expect(studentDeclaration.getByText('En attente', { exact: true })).toBeVisible();

  await logout(page);
  await loginWithCas(page, USERNAME, baseURL);
  await page.goto(declarations);
  const pending = page.getByRole('row').filter({ hasText: commentaire });
  await expect(pending.getByRole('cell', { name: 'Averell', exact: true })).toBeVisible();
  await pending.locator('.dropdown-toggle').click();
  await pending.getByRole('link', { name: 'Consulter', exact: true }).click();
  await expect(page.getByText('justificatif.png', { exact: true })).toBeVisible();
  await page.goto(declarations);
  await pending.locator('.dropdown-toggle').click();
  await pending.getByRole('link', { name: 'Valider', exact: true }).click();
  const validation = pending.locator('.modal').filter({ hasText: 'Elle sera rattachée aux sessions concernées.' });
  await expect(validation.getByText(unjustifiedMotif, { exact: false })).toBeVisible();
  await validation.getByRole('button', { name: 'Valider', exact: true }).click();
  await expect(pending).toHaveCount(0);

  await logout(page);
  await loginWithCas(page, 'averell', baseURL);
  await page.goto(studentSpace);
  await page.getByRole('link', { name: 'Absences', exact: true }).click();
  await expect(studentDeclaration.getByText('Validée', { exact: true })).toBeVisible();
  await page.getByRole('link', { name: 'Historique', exact: true }).click();
  await expect(sessionRow.getByText(motif, { exact: true })).toBeVisible();
});

test('Services de transfert : création manuelle, modification, création puis suppression', async ({ page, baseURL }) => {
  await loginWithCas(page, USERNAME, baseURL);
  await setBooleanConfig(page, 'AFFICHAGE', 'ENABLE_TRANSFERT', true);

  // Le menu admin propose désormais les services de transfert
  await page.goto(`/${CONTEXT_KEY}/dashboard`);
  await expect(page.locator('a.dropdown-item', { hasText: 'Services Transferts' })).toHaveCount(1);

  await createTagTransfert(page, TAG_TRANSFERT_LIBELLE, 'PW_CODE', true);
  await expect(tagTransfertRow(page, TAG_TRANSFERT_LIBELLE).locator('td').nth(2).locator('i.fa-check')).toBeVisible();

  // Modification : libellé et code changés, manuel conservé
  const row = tagTransfertRow(page, TAG_TRANSFERT_LIBELLE);
  await row.locator('.dropdown-toggle').click();
  await row.locator('a.dropdown-item', { hasText: 'Modifier' }).click();
  await expect(page.locator('#manual')).toBeChecked();
  await page.locator('input[name="libelleTag"]').fill(TAG_TRANSFERT_LIBELLE_MODIFIE);
  await page.locator('input[name="codeTag"]').fill('PW_CODE_MODIF');
  await page.locator('input[type="submit"][value="Valider"]').click();
  await page.waitForURL(`**/${CONTEXT_KEY}/admin/tagTransfert`);
  const updatedRow = tagTransfertRow(page, TAG_TRANSFERT_LIBELLE_MODIFIE);
  await expect(updatedRow.locator('td').nth(1)).toHaveText('PW_CODE_MODIF');
  await expect(updatedRow.locator('td').nth(2).locator('i.fa-check')).toBeVisible();
  await expect(tagTransfertRow(page, TAG_TRANSFERT_LIBELLE)).toHaveCount(0);

  // Création d'un second service puis suppression via la modale
  await createTagTransfert(page, TAG_TRANSFERT_A_SUPPRIMER, 'PW_DEL', false);
  const deleteRow = tagTransfertRow(page, TAG_TRANSFERT_A_SUPPRIMER);
  await expect(deleteRow.locator('td').nth(2).locator('i.fa-times')).toBeVisible();
  await deleteRow.locator('.dropdown-toggle').click();
  await deleteRow.locator('a.dropdown-item', { hasText: 'Supprimer' }).click();
  const modal = deleteRow.locator('.modal-warning');
  await expect(modal).toBeVisible();
  await modal.locator('button[type="submit"]').click();
  await page.waitForURL(`**/${CONTEXT_KEY}/admin/tagTransfert`);
  await expect(tagTransfertRow(page, TAG_TRANSFERT_A_SUPPRIMER)).toHaveCount(0);
  await expect(tagTransfertRow(page, TAG_TRANSFERT_LIBELLE_MODIFIE)).toHaveCount(1);
});

test('Assiduité : transfert d’un absent et d’un présent, transfert manuel de l’un et annulation de l’autre', async ({ page, baseURL }) => {
  await loginWithCas(page, USERNAME, baseURL);

  // MA est présente (émargée par WILLIAM), JACK n'est ni l'un ni l'autre
  await addTagCheck(page, sessionId, JACK);

  const assiduiteUrl = `/${CONTEXT_KEY}/manager/assiduite?situation=all&typeIndividu=etu`;
  await page.goto(assiduiteUrl);
  for (const eppn of [AVERELL, MA, JACK]) {
    await expect(page.locator('table.assiduite tbody tr', { hasText: eppn })).toBeVisible();
  }

  // Marquer « à transférer » : JACK, non émargé et sans absence, est ignoré
  let modal = await openTransfertModal(page, [AVERELL, MA, JACK]);
  await modal.locator('label[for="actionTransfertAdd"]').click();
  await modal.locator('#tagTransfertSelect').selectOption({ label: TAG_TRANSFERT_LIBELLE_MODIFIE });
  await modal.locator('#transfertSubmit').click();
  await page.waitForURL(/\/manager\/assiduite/);
  for (const eppn of [AVERELL, MA]) {
    await expect(transfertCell(page, eppn).locator('.badge-transfert')).toHaveText(TAG_TRANSFERT_LIBELLE_MODIFIE);
    await expect(transfertCell(page, eppn).locator('.badge.text-bg-warning')).toBeVisible();
  }
  await expect(transfertCell(page, JACK).locator('.transfert-pill')).toHaveCount(0);

  // Transfert manuel d'AVERELL
  modal = await openTransfertModal(page, [AVERELL]);
  await modal.locator('label[for="actionTransfertManual"]').click();
  await expect(modal.locator('#transfertManualBlock')).toBeVisible();
  await modal.locator('#tagTransfertManualSelect').selectOption({ label: TAG_TRANSFERT_LIBELLE_MODIFIE });
  await modal.locator('#transfertSubmit').click();
  await page.waitForURL(/\/manager\/assiduite/);
  await expect(transfertCell(page, AVERELL).locator('.badge.text-bg-success')).toBeVisible();
  await expect(transfertCell(page, MA).locator('.badge.text-bg-warning')).toBeVisible();

  // Annulation du tag de MA
  modal = await openTransfertModal(page, [MA]);
  await modal.locator('label[for="actionTransfertCancel"]').click();
  await modal.locator('#tagTransfertSelect').selectOption({ label: TAG_TRANSFERT_LIBELLE_MODIFIE });
  await modal.locator('#transfertSubmit').click();
  await page.waitForURL(/\/manager\/assiduite/);
  await expect(transfertCell(page, MA).locator('.transfert-pill')).toHaveCount(0);
  await expect(transfertCell(page, AVERELL).locator('.badge.text-bg-success')).toBeVisible();
});

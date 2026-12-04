import { expect, test } from '@playwright/test';
import { CHEF, MEMBRE, creerTache, seConnecter, titreUnique } from './outils';

test('le chef crée une tâche puis la commente', async ({ page }) => {
  const titre = titreUnique('E2E création');
  await seConnecter(page, CHEF);
  await creerTache(page, titre);

  await page
    .getByRole('row')
    .filter({ hasText: titre })
    .getByRole('button', { name: 'Commentaires de la tâche' })
    .click();
  const dialogue = page.getByRole('dialog');
  await expect(dialogue.getByRole('heading', { name: `Commentaires · ${titre}` })).toBeVisible();
  await dialogue.getByLabel('Votre commentaire').fill('Commentaire écrit par Playwright');
  await dialogue.getByRole('button', { name: 'Publier' }).click();

  await expect(dialogue.getByText('Commentaire écrit par Playwright')).toBeVisible();
  await expect(dialogue.locator('.author').last()).toContainText('Marwa');
});

test('un membre ne voit pas une tâche qui ne lui est pas assignée', async ({ page, browser }) => {
  const titre = titreUnique('E2E non assignée');
  await seConnecter(page, CHEF);
  await creerTache(page, titre);

  // Un autre navigateur, sans cookies ni jeton partagés : le membre
  const contexteMembre = await browser.newContext();
  const membre = await contexteMembre.newPage();
  await seConnecter(membre, MEMBRE);
  const listeChargee = membre.waitForResponse(
    (r) => r.url().includes('/api/tasks') && r.request().method() === 'GET' && r.ok(),
  );
  await membre.goto('/tasks');
  await listeChargee;

  await expect(membre.getByRole('heading', { name: 'Mes tâches' })).toBeVisible();
  await expect(membre.getByText(titre)).toHaveCount(0);
  await contexteMembre.close();
});

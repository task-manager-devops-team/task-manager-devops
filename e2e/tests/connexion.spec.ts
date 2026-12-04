import { expect, test } from '@playwright/test';
import { CHEF, seConnecter } from './outils';

test('refuse un mauvais mot de passe et reste sur la page de connexion', async ({ page }) => {
  await page.goto('/login');
  await page.getByLabel('Email', { exact: true }).fill(CHEF);
  await page.getByLabel('Mot de passe', { exact: true }).fill('mauvais-mot-de-passe');
  await page.getByRole('button', { name: 'Se connecter' }).click();

  await expect(page.getByRole('alert')).toHaveText('Email ou mot de passe incorrect.');
  await expect(page).toHaveURL(/\/login$/);
});

test('connecte le chef de projet et ouvre le tableau de bord', async ({ page }) => {
  await seConnecter(page, CHEF);

  await expect(page.getByRole('heading', { name: 'Tableau de bord' })).toBeVisible();
});

test('une page protégée renvoie vers la connexion sans jeton', async ({ page }) => {
  await page.goto('/tasks');

  await expect(page).toHaveURL(/\/login/);
});

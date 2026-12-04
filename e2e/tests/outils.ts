import { expect, type Page } from '@playwright/test';

/** Comptes du jeu de données de démo (scripts/seed-demo.sql). */
export const CHEF = 'marwa@test.com';
export const MEMBRE = 'wiam@test.com';
export const MOT_DE_PASSE = 'Test1234!';

/** Un titre unique pour ne pas dépendre des données déjà présentes. */
export function titreUnique(prefixe: string): string {
  return `${prefixe} ${Date.now()}`;
}

export async function seConnecter(page: Page, email: string): Promise<void> {
  await page.goto('/login');
  await page.getByLabel('Email', { exact: true }).fill(email);
  await page.getByLabel('Mot de passe', { exact: true }).fill(MOT_DE_PASSE);
  await page.getByRole('button', { name: 'Se connecter' }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
}

export async function creerTache(page: Page, titre: string): Promise<void> {
  await page.goto('/tasks/new');
  await page.getByLabel('Titre').fill(titre);
  await page.getByRole('button', { name: 'Créer la tâche' }).click();
  await expect(page).toHaveURL(/\/tasks$/);
  await expect(page.getByRole('row').filter({ hasText: titre })).toBeVisible();
}

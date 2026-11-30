import { routes } from './app.routes';

describe('Routes : chargement différé (lazy loading)', () => {
  const lazy = routes.filter((r) => r.loadComponent);

  it('seule la page de connexion est chargée dès le départ', () => {
    const eager = routes.filter((r) => r.component).map((r) => r.path);
    expect(eager).toEqual(['login']);
    expect(lazy.length).toBe(12);
  });

  it('chaque page différée se charge sans erreur', async () => {
    for (const route of lazy) {
      const component = await route.loadComponent!();
      expect(component, `route ${route.path}`).toBeTruthy();
    }
  });

  it('les pages internes restent protégées par la garde', () => {
    const publicPaths = ['forgot-password', 'register', 'reset-password'];
    for (const route of lazy.filter((r) => !publicPaths.includes(r.path!))) {
      expect(route.canActivate?.length, `route ${route.path}`).toBe(1);
    }
  });
});
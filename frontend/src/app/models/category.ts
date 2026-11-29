export interface Category {
  id: number;
  name: string;
  /** Couleur au format #RRGGBB. */
  color: string;
  /** Nombre de tâches non archivées qui portent cette catégorie. */
  taskCount: number;
}

/** Données envoyées pour créer ou modifier une catégorie. */
export interface CategoryCreate {
  name: string;
  color: string;
}

/** Catégorie telle qu'elle apparaît sur une tâche. */
export interface CategoryRef {
  id: number;
  name: string;
  color: string;
}

/** Couleurs proposées : assez foncées pour un texte blanc lisible. */
export const CATEGORY_COLORS = ['#7b3fa0', '#c2185b', '#d32f2f', '#e65100', '#2e7d32', '#00838f', '#1565c0', '#455a64'];
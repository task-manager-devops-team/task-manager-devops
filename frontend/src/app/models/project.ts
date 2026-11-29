export interface Project {
  id: number;
  name: string;
  description: string | null;
  /** Nombre de tâches non archivées rattachées au projet. */
  taskCount: number;
}

/** Données envoyées pour créer ou renommer un projet. */
export interface ProjectCreate {
  name: string;
  description: string | null;
}
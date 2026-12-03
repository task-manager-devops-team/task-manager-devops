/** US15 : un commentaire de tâche. */
export interface TaskComment {
  id: number;
  taskId: number;
  authorName: string;
  content: string;
  /** Date et heure au format ISO 8601. */
  createdAt: string;
  /** Vrai si l'utilisateur connecté peut le supprimer (son auteur ou le chef de projet). */
  canDelete: boolean;
}

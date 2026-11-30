export type HistoryAction =
  | 'CREATED'
  | 'UPDATED'
  | 'STATUS_CHANGED'
  | 'ASSIGNED'
  | 'ARCHIVED'
  | 'RESTORED'
  | 'DELETED';

/**
 * Une ligne d'historique (US12).
 * - STATUS_CHANGED : from / to = codes de statut (TODO, IN_PROGRESS, DONE)
 * - ASSIGNED : from / to = noms des responsables (null = non assigné)
 * - UPDATED : to = champs modifiés, séparés par des virgules (ex. "title,priority")
 */
export interface HistoryEvent {
  id: number;
  taskId: number;
  taskTitle: string;
  action: HistoryAction;
  actor: string;
  /** Date et heure au format ISO 8601. */
  at: string;
  from: string | null;
  to: string | null;
}
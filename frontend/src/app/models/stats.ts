import { TaskPriority, TaskStatus } from './task';

/** Tâches d'un membre ou d'un projet, par statut. id null = « Non assigné » ou « Sans projet ». */
export interface GroupCount {
  id: number | null;
  name: string;
  total: number;
  todo: number;
  inProgress: number;
  done: number;
}

/** Une journée de la courbe : tâches créées et tâches terminées ce jour-là. */
export interface DayCount {
  /** Date au format AAAA-MM-JJ. */
  date: string;
  created: number;
  completed: number;
}

export interface Stats {
  /** TEAM : chef de projet (toute l'équipe) · MINE : membre (ses tâches). */
  scope: 'TEAM' | 'MINE';
  total: number;
  overdue: number;
  /** Tâches non terminées dont l'échéance est aujourd'hui ou demain. */
  dueSoon: number;
  byStatus: Record<TaskStatus, number>;
  byPriority: Record<TaskPriority, number>;
  byAssignee: GroupCount[];
  byProject: GroupCount[];
  trend: DayCount[];
}

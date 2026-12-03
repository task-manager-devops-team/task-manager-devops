import { TaskStatus } from './task';

/** US16 : une de mes tâches qui arrive à échéance dans les 24 h, ou qui est en retard. */
export interface Reminder {
  taskId: number;
  title: string;
  /** Date au format AAAA-MM-JJ. */
  dueDate: string;
  status: TaskStatus;
  overdue: boolean;
  /** Vrai si le mail de rappel est déjà parti. */
  reminderSent: boolean;
}

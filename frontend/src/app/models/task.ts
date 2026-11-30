import { CategoryRef } from './category';

export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'DONE';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH';

export interface Task {
  id: number;
  title: string;
  description?: string;
  priority: TaskPriority;
  dueDate?: string;
  status: TaskStatus;
  assigneeId?: number;
  assigneeName?: string;
  archived?: boolean;
  projectId?: number | null;
  projectName?: string | null;
  categoryIds?: number[];
  categories?: CategoryRef[];
}

export interface TaskCreate {
  categoryIds?: number[];
  projectId?: number | null;
  title: string;
  description?: string;
  priority: TaskPriority;
  dueDate?: string;
  status: TaskStatus;
  assigneeId?: number;
}
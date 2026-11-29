export type MemberRole = 'CHEF_PROJET' | 'MEMBRE';

export interface Member {
  id: number;
  name: string;
  email: string;
  role: MemberRole;
  active: boolean;
}

/** Données envoyées pour ajouter ou modifier un membre. */
export interface MemberCreate {
  name: string;
  email: string;
  role: MemberRole;
}
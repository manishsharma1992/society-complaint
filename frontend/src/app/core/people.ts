import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { API, SOCIETY_ID } from './api';

export const COMMITTEE_TITLES = ['CHAIRMAN', 'SECRETARY', 'TREASURER', 'COMMITTEE_MEMBER'] as const;
export type CommitteeTitle = (typeof COMMITTEE_TITLES)[number];

export const TRADES = ['PLUMBER', 'ELECTRICIAN', 'HOUSEKEEPING', 'TOWER_SECURITY_DAY', 'TOWER_SECURITY_NIGHT', 'COMMON_AREA_SECURITY', 'GARDENER'] as const;
export type Trade = (typeof TRADES)[number];
/** Labels beside a name: they permit nothing. */
export type Tag = 'SOCIETY_ADMIN' | 'TOWER_ADMIN' | CommitteeTitle | Trade;

export interface Person {
  id: number;
  name: string;
  /** their place on the society's committee: only a label */
  committeeTitle?: CommitteeTitle | null;
  /** what a staff member does: only a label */
  trade?: Trade | null;
  societyAdmin?: boolean;
  towerAdmin?: boolean;
}

export interface TowerAdmin { towerId: number; user: Person }

/** No tower IDs: they work in all towers. */
export interface StaffTowers { user: Person; towerIds: number[] }

const tagsOf = (p: Person): Tag[] => [p.societyAdmin ? 'SOCIETY_ADMIN' : null, p.towerAdmin ? 'TOWER_ADMIN' : null, p.committeeTitle, p.trade].filter((tag): tag is Tag => !!tag);

/** Names of the people on complaints and comments (names only; phone numbers are never shared). */
@Injectable({ providedIn: 'root' })
export class People {
  private readonly http = inject(HttpClient);
  private readonly asked = new Set<number>();
  readonly names = signal<Record<number, string>>({});
  readonly tags = signal<Record<number, Tag[]>>({});

  /** Whom an admin can assign work to (tower admins: for work they pass on, e.g. lifts). */
  withRole(role: 'STAFF' | 'TOWER_ADMIN' = 'STAFF'): Observable<Person[]> {
    return this.http
      .get<Person[]>(`${API}/identity/societies/${SOCIETY_ID}/users`, { params: { role } })
      .pipe(tap((people) => this.remember(people)));
  }

  /** The residents (or staff) whose name comes closest to this text (at most ten), also when it is misspelt. */
  findByName(name: string, role: 'RESIDENT' | 'STAFF' = 'RESIDENT'): Observable<Person[]> {
    return this.http
      .get<Person[]>(`${API}/identity/societies/${SOCIETY_ID}/users`, { params: { role, name } })
      .pipe(tap((people) => this.remember(people)));
  }

  committeeMembers(): Observable<Person[]> {
    return this.http
      .get<Person[]>(`${API}/identity/societies/${SOCIETY_ID}/committee`)
      .pipe(tap((people) => this.remember(people)));
  }

  /** The society admin labels a resident as chairman, secretary, ...; null takes the label away. */
  setCommitteeTitle(userId: number, title: CommitteeTitle | null): Observable<Person> {
    return this.http
      .put<Person>(`${API}/identity/societies/${SOCIETY_ID}/users/${userId}/committee`, { title })
      .pipe(tap((person) => this.remember([person])));
  }

  /** The society admin says what a staff member does; null takes the label away. */
  setTrade(userId: number, trade: Trade | null): Observable<Person> {
    return this.http
      .put<Person>(`${API}/identity/societies/${SOCIETY_ID}/users/${userId}/trade`, { trade })
      .pipe(tap((person) => this.remember([person])));
  }

  /** Who manages which tower; someone with two towers appears twice (society admin only). */
  towerAdmins(): Observable<TowerAdmin[]> {
    return this.http
      .get<TowerAdmin[]>(`${API}/identity/societies/${SOCIETY_ID}/users/tower-admins`)
      .pipe(tap((admins) => this.remember(admins.map((a) => a.user))));
  }

  makeTowerAdmin(userId: number, towerId: number): Observable<unknown> {
    return this.http.post(`${API}/identity/societies/${SOCIETY_ID}/users/${userId}/roles`, { role: 'TOWER_ADMIN', towerId });
  }

  removeTowerAdmin(userId: number, towerId: number): Observable<unknown> {
    return this.http.delete(`${API}/identity/societies/${SOCIETY_ID}/users/${userId}/roles`, { params: { role: 'TOWER_ADMIN', towerId } });
  }

  /** Which towers each staff member works in (admins only). */
  staffTowers(): Observable<StaffTowers[]> {
    return this.http
      .get<StaffTowers[]>(`${API}/identity/societies/${SOCIETY_ID}/users/staff-towers`)
      .pipe(tap((staff) => this.remember(staff.map((s) => s.user))));
  }

  /** Sets all their towers at once; an empty list means all towers. Tower admins may change only their own towers. */
  setStaffTowers(userId: number, towerIds: number[]): Observable<StaffTowers> {
    return this.http.put<StaffTowers>(`${API}/identity/societies/${SOCIETY_ID}/users/${userId}/towers`, { towerIds });
  }

  /** Looks up the names not known yet, 100 to a request (the server's limit). */
  ensure(ids: number[]): void {
    const missing = [...new Set(ids)].filter((id) => !this.asked.has(id));
    missing.forEach((id) => this.asked.add(id));
    for (let i = 0; i < missing.length; i += 100) {
      const ids = missing.slice(i, i + 100);
      this.http
        .get<Person[]>(`${API}/identity/societies/${SOCIETY_ID}/users`, { params: { ids: ids.join(',') } })
        .subscribe({
          next: (people) => this.remember(people),
          error: () => ids.forEach((id) => this.asked.delete(id)),
        });
    }
  }

  private remember(people: Person[]): void {
    this.names.update((names) => ({ ...names, ...Object.fromEntries(people.map((p) => [p.id, p.name])) }));
    this.tags.update((all) => ({ ...all, ...Object.fromEntries(people.map((p) => [p.id, tagsOf(p)])) }));
  }
}

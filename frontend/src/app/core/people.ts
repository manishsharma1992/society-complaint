import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { API, SOCIETY_ID } from './api';

export const COMMITTEE_TITLES = ['CHAIRMAN', 'SECRETARY', 'TREASURER', 'COMMITTEE_MEMBER'] as const;
export type CommitteeTitle = (typeof COMMITTEE_TITLES)[number];

export interface Person {
  id: number;
  name: string;
  /** their place on the society's committee: only a label */
  committeeTitle?: CommitteeTitle | null;
}

/** Names of the people on complaints and comments (names only; phone numbers are never shared). */
@Injectable({ providedIn: 'root' })
export class People {
  private readonly http = inject(HttpClient);
  private readonly asked = new Set<number>();
  readonly names = signal<Record<number, string>>({});
  readonly committee = signal<Record<number, CommitteeTitle | null>>({});

  /** Whom an admin can assign work to (tower admins: for work they pass on, e.g. lifts). */
  withRole(role: 'STAFF' | 'TOWER_ADMIN' = 'STAFF'): Observable<Person[]> {
    return this.http
      .get<Person[]>(`${API}/identity/societies/${SOCIETY_ID}/users`, { params: { role } })
      .pipe(tap((people) => this.remember(people)));
  }

  /** The residents whose name comes closest to this text (at most ten), also when it is misspelt. */
  findResidents(name: string): Observable<Person[]> {
    return this.http
      .get<Person[]>(`${API}/identity/societies/${SOCIETY_ID}/users`, { params: { role: 'RESIDENT', name } })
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
    this.committee.update((all) => ({ ...all, ...Object.fromEntries(people.map((p) => [p.id, p.committeeTitle ?? null])) }));
  }
}

import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { API, SOCIETY_ID } from './api';

export interface StaffRating {
  staffId: number;
  averageStars: number;
  ratings: number;
}

/** The average stars of each staff member with enough ratings to show; fetched once, and again after someone rates. */
@Injectable({ providedIn: 'root' })
export class StaffRatings {
  private readonly http = inject(HttpClient);
  readonly byStaff = signal<Record<number, StaffRating>>({});

  constructor() {
    this.refresh();
  }

  refresh(): void {
    this.http.get<StaffRating[]>(`${API}/complaint/societies/${SOCIETY_ID}/staff-ratings`).subscribe({
      next: (all) => this.byStaff.set(Object.fromEntries(all.map((r) => [r.staffId, r]))),
      error: () => {}, // the name simply shows without stars
    });
  }
}

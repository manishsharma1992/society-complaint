import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, concatMap, from, map, of, shareReplay, switchMap, tap, toArray, catchError } from 'rxjs';
import { API, SOCIETY_ID } from './api';
import { Category, Complaint, ComplaintStatus, Estimate, Scope } from './models';
import { Lang } from './language';

export interface ComplaintTranslation {
  language: Lang;
  title: string;
  description: string | null;
  comments: { sequence: number; text: string }[];
}

export interface NewComplaint {
  scope: Scope;
  flatId: number | null;
  towerId: number | null;
  categoryId: number;
  title: string;
  description: string | null;
}

export interface Mailbox {
  towerId: number;
  email: string;
}

interface UploadTicket {
  storageKey: string;
  uploadUrl: string;
  method: string;
  headers: Record<string, string>;
}

/** One staff member's row of the staff report (complaints raised in the period and assigned to them). */
export interface WorkRating {
  /** 1 to 5; null when not rated yet */
  stars: number | null;
  comment: string | null;
  ratedAt: string | null;
  mayRate: boolean;
}

export interface StaffPerformance {
  staffId: number;
  assigned: number;
  started: number;
  resolved: number;
  rejected: number;
  medianMinutesToStart: number | null;
  medianMinutesToResolve: number | null;
  resolvedWithinSla: number;
  openNow: number;
  overdueNow: number;
  /** residents' average for the complaints resolved in the period; null without any */
  averageStars: number | null;
  ratings: number;
}

/** Automatic assignment; `staff` lists who handles which categories and is empty for non-admins. */
export interface AutoAssignment {
  on: boolean;
  staff: { staffId: number; categoryIds: number[] }[];
}

const BASE = `${API}/complaint/societies/${SOCIETY_ID}`;

@Injectable({ providedIn: 'root' })
export class ComplaintsApi {
  private readonly http = inject(HttpClient);
  private categories$?: Observable<Category[]>;

  list(filters: { status?: ComplaintStatus; towerId?: number; assignedTo?: number } = {}): Observable<Complaint[]> {
    return this.http.get<Complaint[]>(`${BASE}/complaints`, { params: { ...filters, size: 50 } });
  }

  assign(id: number, staffId: number): Observable<Complaint> {
    return this.http.post<Complaint>(`${BASE}/complaints/${id}/assign`, { staffId });
  }

  start(id: number): Observable<Complaint> {
    return this.http.post<Complaint>(`${BASE}/complaints/${id}/start`, {});
  }

  resolve(id: number, note: string | null): Observable<Complaint> {
    return this.http.post<Complaint>(`${BASE}/complaints/${id}/resolve`, note ? { note } : {});
  }

  reject(id: number, reason: string): Observable<Complaint> {
    return this.http.post<Complaint>(`${BASE}/complaints/${id}/reject`, { reason });
  }

  /** Admins see every staff member (a tower admin only for their tower); staff see only themselves. */
  staffReport(from: string, to: string, towerId: number | null): Observable<StaffPerformance[]> {
    const params: Record<string, string | number> = { from, to };
    if (towerId !== null) params['towerId'] = towerId;
    return this.http.get<StaffPerformance[]>(`${BASE}/reports/staff`, { params });
  }

  /** The same report as a PDF, for admins. */
  staffReportPdf(from: string, to: string, towerId: number | null, lang: string): Observable<Blob> {
    const params: Record<string, string | number> = { from, to, lang };
    if (towerId !== null) params['towerId'] = towerId;
    return this.http.get(`${BASE}/reports/staff/pdf`, { params, responseType: 'blob' });
  }

  get(id: number): Observable<Complaint> {
    return this.http.get<Complaint>(`${BASE}/complaints/${id}`);
  }

  /** Whether complaints are assigned automatically and, for admins, who handles which categories. */
  autoAssignment(): Observable<AutoAssignment> {
    return this.http.get<AutoAssignment>(`${BASE}/auto-assignment`);
  }

  switchAutoAssignment(on: boolean): Observable<AutoAssignment> {
    return this.http.put<AutoAssignment>(`${BASE}/auto-assignment`, { on });
  }

  setStaffCategories(staffId: number, categoryIds: number[]): Observable<AutoAssignment> {
    return this.http.put<AutoAssignment>(`${BASE}/auto-assignment/staff/${staffId}`, { categoryIds });
  }

  /** Where each tower's monthly report is emailed to; for the society admin only. */
  reportMailboxes(): Observable<Mailbox[]> {
    return this.http.get<Mailbox[]>(`${BASE}/report-mailboxes`);
  }

  /** An empty address stops the tower's emails. */
  setReportMailbox(towerId: number, email: string): Observable<Mailbox[]> {
    return this.http.put<Mailbox[]>(`${BASE}/report-mailboxes/${towerId}`, { email });
  }

  /** The categories change rarely: fetched once per visit. */
  categories(): Observable<Category[]> {
    this.categories$ ??= this.http.get<Category[]>(`${BASE}/categories`).pipe(shareReplay(1));
    return this.categories$;
  }

  /** The complaint's title, description and comments machine-translated into the reader's language. */
  translation(id: number, lang: Lang): Observable<ComplaintTranslation> {
    return this.http.get<ComplaintTranslation>(`${BASE}/complaints/${id}/translations/${lang}`);
  }

  comment(id: number, text: string): Observable<Complaint> {
    return this.http.post<Complaint>(`${BASE}/complaints/${id}/comments`, { text });
  }

  /** How long it will take; the resident is told. */
  giveEstimate(id: number, estimate: Estimate): Observable<Complaint> {
    return this.http.post<Complaint>(`${BASE}/complaints/${id}/estimate`, { estimate });
  }

  /** What the person who raised it thought of the work; refused to staff and other residents. */
  rating(id: number): Observable<WorkRating> {
    return this.http.get<WorkRating>(`${BASE}/complaints/${id}/rating`);
  }

  rate(id: number, stars: number, comment: string | null): Observable<WorkRating> {
    return this.http.put<WorkRating>(`${BASE}/complaints/${id}/rating`, { stars, comment });
  }

  /** The person who raised it confirms the fix. */
  close(id: number): Observable<Complaint> {
    return this.http.post<Complaint>(`${BASE}/complaints/${id}/close`, {});
  }

  raise(complaint: NewComplaint): Observable<Complaint> {
    return this.http.post<Complaint>(`${BASE}/complaints`, complaint);
  }

  /**
   * Uploads photos one after another straight to object storage (never through our server), then attaches each.
   * Emits how many of them made it; a failed photo does not undo the complaint.
   */
  attachPhotos(complaintId: number, photos: Blob[], onEach: (attempted: number) => void = () => {}): Observable<number> {
    return from(photos).pipe(
      concatMap((photo, index) =>
        this.uploadOne(complaintId, photo).pipe(
          map(() => 1),
          catchError(() => of(0)),
          tap(() => onEach(index + 1)),
        ),
      ),
      toArray(),
      map((results) => results.reduce((sum, ok) => sum + ok, 0)),
    );
  }

  private uploadOne(complaintId: number, photo: Blob): Observable<unknown> {
    return this.http
      .post<UploadTicket>(`${BASE}/complaints/${complaintId}/photos/upload-url`, {
        contentType: photo.type,
        sizeBytes: photo.size,
      })
      .pipe(
        switchMap((ticket) =>
          this.http
            .put(ticket.uploadUrl, photo, { headers: ticket.headers, responseType: 'text' })
            .pipe(map(() => ticket.storageKey)),
        ),
        switchMap((storageKey) =>
          this.http.post<Complaint>(`${BASE}/complaints/${complaintId}/photos`, { storageKey }),
        ),
      );
  }
}

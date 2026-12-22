import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { API, SOCIETY_ID } from './api';
import { Lang } from './language';

export type UserStatus = 'VERIFIED' | 'PENDING' | 'ACTIVE' | 'REJECTED';
export type RoleName = 'RESIDENT' | 'STAFF' | 'TOWER_ADMIN' | 'SOCIETY_ADMIN';

export interface Role {
  role: RoleName;
  societyId: number;
  towerId: number | null;
}

export interface User {
  id: number;
  phone: string;
  name: string | null;
  status: UserStatus;
  roles: Role[];
  /** A flat with OWNER or TENANT, or STAFF without a flat. */
  claim: { societyId: number; flatId: number | null; occupancy: 'OWNER' | 'TENANT' | 'STAFF' } | null;
  rejectionReason: string | null;
  /** runs the platform: decides which add-ons each society may use */
  platformOwner?: boolean;
  /** agreed to WhatsApp updates on their complaints and jobs (Seva) */
  whatsappUpdates?: boolean;
  /** the language of their WhatsApp messages */
  language?: Lang;
}

interface Session {
  token: string;
  expiresAt: string;
  user: User;
}

export interface OtpSent {
  sentTo: string;
  expiresInSeconds: number;
  resendAfterSeconds: number;
}

export interface WhatsAppLoginStarted {
  requestId: string;
  /** shown big; the person sends it to us on WhatsApp */
  code: string;
  expiresInSeconds: number;
  link: string;
}

export interface WhatsAppLoginStatus {
  status: 'PENDING' | 'EXPIRED' | 'LOGGED_IN';
  session?: Session;
}

const STORAGE_KEY = 'mycity.session';

/** The logged-in user and their login token. The token stays on this device only. */
@Injectable({ providedIn: 'root' })
export class SessionStore {
  private readonly http = inject(HttpClient);
  private readonly session = signal<Session | null>(read());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly token = computed(() => this.session()?.token ?? null);
  readonly signedIn = computed(() => this.session() !== null);

  requestCode(phone: string): Observable<OtpSent> {
    return this.http.post<OtpSent>(`${API}/identity/login/otp`, { phone });
  }

  verify(phone: string, code: string): Observable<Session> {
    return this.http
      .post<Session>(`${API}/identity/login/verify`, { phone, code })
      .pipe(tap((session) => this.store(session)));
  }

  startWhatsAppLogin(language: Lang): Observable<WhatsAppLoginStarted> {
    return this.http.post<WhatsAppLoginStarted>(`${API}/identity/login/whatsapp`, { language });
  }

  /** POST, so the request id never lands in an access log. Stores the session once the login is confirmed. */
  whatsAppLoginStatus(requestId: string): Observable<WhatsAppLoginStatus> {
    return this.http
      .post<WhatsAppLoginStatus>(`${API}/identity/login/whatsapp/status`, { requestId })
      .pipe(tap((r) => r.session && this.store(r.session)));
  }

  /**
   * Swaps the token for a fresh one with the user's current status and roles (after an approval or a new role),
   * without a new code; it still ends when this login ends.
   */
  renew(): Observable<Session> {
    return this.http.post<Session>(`${API}/identity/me/session`, {}).pipe(tap((session) => this.store(session)));
  }

  /** Self sign-up: who they are and which flat they live in (staff: none), for the society admin to approve. */
  register(registration: { name: string; flatId?: number; occupancy: 'OWNER' | 'TENANT' | 'STAFF' }): Observable<User> {
    return this.http
      .post<User>(`${API}/identity/me/registration`, { ...registration, societyId: SOCIETY_ID })
      .pipe(tap((user) => this.store({ ...this.session()!, user })));
  }

  /** WhatsApp updates on or off; the messages come in the given language (the app's current one). */
  setWhatsAppUpdates(on: boolean, language: Lang): Observable<User> {
    return this.http
      .put<User>(`${API}/identity/me/whatsapp`, { on, language })
      .pipe(tap((user) => this.store({ ...this.session()!, user })));
  }

  signOut(): void {
    this.store(null);
  }

  private store(session: Session | null): void {
    this.session.set(session);
    try {
      if (session) {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
      } else {
        localStorage.removeItem(STORAGE_KEY);
      }
    } catch {
      // private mode or blocked storage: the session simply lasts for this tab
    }
  }
}

function read(): Session | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    const session = raw ? (JSON.parse(raw) as Session) : null;
    return session && new Date(session.expiresAt) > new Date() ? session : null;
  } catch {
    return null;
  }
}

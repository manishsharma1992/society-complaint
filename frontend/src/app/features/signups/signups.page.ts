import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { HlmSpinnerImports } from '@spartan-ng/helm/spinner';
import { RegistrationsApi } from '../../core/registrations';
import { ResidencyApi } from '../../core/residency';
import { Tower } from '../../core/models';
import { User } from '../../core/session';
import { HAS_COMPLAINTS } from '../../site';
import { ListState } from '../../shared/complaint-list';

/**
 * People who signed up, waiting for the society admin to approve them (or not, with a reason). On Seva staff sign up
 * too: approving them needs the towers they work in.
 */
@Component({
  selector: 'app-signups-page',
  imports: [TranslocoDirective, HlmButtonImports, HlmSpinnerImports],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './signups.page.html',
  styleUrl: './signups.page.css',
})
export default class SignupsPage {
  private readonly api = inject(RegistrationsApi);
  private readonly residency = inject(ResidencyApi);
  protected readonly flatLabels = this.residency.flatLabels;

  protected readonly state = signal<ListState>('loading');
  protected readonly pending = signal<User[]>([]);
  /** Who was just approved or turned down, so the admin sees it happen before the row leaves. */
  protected readonly decided = signal<Record<number, 'ACTIVE' | 'REJECTED'>>({});
  protected readonly busy = signal<number | null>(null);
  protected readonly failed = signal<number | null>(null);
  protected readonly failure = signal('act.failed');
  protected readonly rejecting = signal<number | null>(null);
  protected readonly reason = signal('');
  protected readonly reasonValid = computed(() => this.reason().trim().length > 0 && this.reason().trim().length <= 500);
  /** Seva only: a compile-time constant, so the feed build drops these texts. */
  protected readonly staffTexts = HAS_COMPLAINTS
    ? { resident: 'role.RESIDENT', staff: 'role.STAFF', towers: 'signups.towersLabel', all: 'signups.allTowers', help: 'signups.towersHelp', approved: 'signups.approvedStaff' }
    : null;
  protected readonly towers = signal<Tower[]>([]);
  /** For each staff sign-up, the towers picked so far; 'ALL' for all of them. */
  protected readonly picks = signal<Record<number, number[] | 'ALL'>>({});

  constructor() {
    this.load();
    if (HAS_COMPLAINTS) this.residency.towers().subscribe({ next: (towers) => this.towers.set(towers), error: () => {} });
  }

  protected isStaff(user: User): boolean {
    return user.claim?.occupancy === 'STAFF';
  }

  protected picked(user: User, towerId: number): boolean {
    const pick = this.picks()[user.id];
    return Array.isArray(pick) && pick.includes(towerId);
  }

  protected toggleTower(user: User, towerId: number): void {
    this.picks.update((p) => {
      const now = Array.isArray(p[user.id]) ? (p[user.id] as number[]) : [];
      return { ...p, [user.id]: now.includes(towerId) ? now.filter((t) => t !== towerId) : [...now, towerId] };
    });
  }

  protected toggleAll(user: User): void {
    this.picks.update((p) => ({ ...p, [user.id]: p[user.id] === 'ALL' ? [] : 'ALL' }));
  }

  protected canApprove(user: User): boolean {
    const pick = this.picks()[user.id];
    return !this.isStaff(user) || pick === 'ALL' || (Array.isArray(pick) && pick.length > 0);
  }

  protected load(): void {
    this.state.set('loading');
    this.api.pending().subscribe({
      next: (users) => {
        this.residency.ensureFlatLabels(users.flatMap((u) => (u.claim?.flatId != null ? [u.claim.flatId] : [])));
        this.pending.set(users);
        this.state.set('ready');
      },
      error: () => this.state.set('error'),
    });
  }

  protected approve(user: User): void {
    if (!this.canApprove(user)) return;
    const pick = this.picks()[user.id];
    const staffTowerIds = this.isStaff(user) ? (pick === 'ALL' ? [] : (pick as number[])) : undefined;
    this.decide(user, this.api.approve(user.id, staffTowerIds));
  }

  protected reject(user: User): void {
    if (this.reasonValid()) this.decide(user, this.api.reject(user.id, this.reason().trim()));
  }

  protected startRejecting(user: User): void {
    this.reason.set('');
    this.rejecting.set(user.id);
  }

  private decide(user: User, call: ReturnType<RegistrationsApi['approve']>): void {
    if (this.busy() !== null) return;
    this.busy.set(user.id);
    this.failed.set(null);
    call.subscribe({
      next: (updated) => {
        this.busy.set(null);
        this.rejecting.set(null);
        this.decided.update((d) => ({ ...d, [user.id]: updated.status === 'ACTIVE' ? 'ACTIVE' : 'REJECTED' }));
      },
      error: (e: unknown) => {
        this.busy.set(null);
        this.failure.set(e instanceof HttpErrorResponse && e.status === 409 ? 'signups.flatFull' : 'act.failed');
        this.failed.set(user.id);
      },
    });
  }
}

import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { HlmSpinnerImports } from '@spartan-ng/helm/spinner';
import { Flat, Tower } from '../../core/models';
import { ResidencyApi } from '../../core/residency';
import { SessionStore } from '../../core/session';
import { LanguageService } from '../../core/language';
import { HAS_COMPLAINTS } from '../../site';
import { LanguageSwitch } from '../../shared/language-switch';

type Step = 1 | 2 | 3;

/** "asha  rani" becomes "Asha Rani"; the other letters stay as typed. The server does the same. */
const capitalized = (name: string) => name.trim().replace(/\s+/g, ' ').replace(/(^|\s)\p{Ll}/gu, (start) => start.toUpperCase());

/**
 * Self sign-up: a name, the flat, owner or tenant; the society admin then approves. Only what the admin needs to
 * check that someone lives there is asked (India DPDP Act). On Seva staff sign up too, with no flat: the admin
 * picks their towers. While waiting, this page shows the request.
 */
@Component({
  selector: 'app-register-page',
  imports: [TranslocoDirective, HlmButtonImports, HlmSpinnerImports, LanguageSwitch],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './register.page.html',
  styleUrl: './register.page.css',
})
export default class RegisterPage {
  private readonly session = inject(SessionStore);
  private readonly residency = inject(ResidencyApi);
  private readonly router = inject(Router);
  protected readonly user = this.session.user;
  protected readonly flatLabels = this.residency.flatLabels;

  protected readonly step = signal<Step>(1);
  protected readonly direction = signal<'forward' | 'back'>('forward');
  // One name is stored; a rejected person trying again gets theirs back, split at the last space.
  private readonly storedName = (this.user()?.name ?? '').trim();
  protected readonly firstName = signal(this.storedName.includes(' ') ? this.storedName.slice(0, this.storedName.lastIndexOf(' ')) : this.storedName);
  protected readonly lastName = signal(this.storedName.includes(' ') ? this.storedName.slice(this.storedName.lastIndexOf(' ') + 1) : '');
  protected readonly capitalized = capitalized;
  protected readonly name = computed(() => `${capitalized(this.firstName())} ${capitalized(this.lastName())}`);
  protected readonly towers = signal<Tower[]>([]);
  protected readonly towerId = signal<number | null>(null);
  protected readonly flats = signal<Flat[]>([]);
  protected readonly loadingFlats = signal(false);
  protected readonly floor = signal<number | null>(null);
  protected readonly flatId = signal<number | null>(null);
  protected readonly occupancy = signal<'OWNER' | 'TENANT' | null>(null);

  protected readonly sending = signal(false);
  /** WhatsApp updates: off unless the person ticks it (consent). */
  protected readonly whatsapp = signal(false);
  /** Seva only: a compile-time constant, so the feed build drops these texts entirely. */
  protected readonly whatsappTexts = HAS_COMPLAINTS ? { on: 'profile.whatsappOn', explain: 'profile.whatsappExplain' } : null;
  /** Seva only, like the texts above: staff sign up there; the feed is for residents. */
  protected readonly staffTexts = HAS_COMPLAINTS
    ? { iAm: 'register.iAm', resident: 'register.resident', residentHelp: 'register.residentHelp', staff: 'signups.STAFF',
        staffHelp: 'register.staffHelp', title: 'register.staffTitle', reviewNote: 'register.staffReviewNote' }
    : null;
  protected readonly staff = signal(this.user()?.claim?.occupancy === 'STAFF');
  /** Staff skip the flat (step 2). */
  protected readonly steps = computed<Step[]>(() => (this.staff() ? [1, 3] : [1, 2, 3]));
  protected readonly position = computed(() => this.steps().indexOf(this.step()) + 1);
  private readonly language = inject(LanguageService);
  protected readonly error = signal<string | null>(null);
  protected readonly checking = signal(false);
  protected readonly stillWaiting = signal(false);

  protected readonly waiting = computed(() => this.user()?.status === 'PENDING');
  protected readonly nameValid = computed(() => this.firstName().trim().length > 0 && this.lastName().trim().length > 0 && this.name().length <= 100);
  protected readonly floors = computed(() => [...new Set(this.flats().map((f) => f.floor))].sort((a, b) => a - b));
  protected readonly flatsOnFloor = computed(() => this.flats().filter((f) => f.floor === this.floor()).sort((a, b) => a.number - b.number));
  protected readonly chosenFlat = computed(() => this.flats().find((f) => f.id === this.flatId()) ?? null);

  constructor() {
    this.residency.towers().subscribe({ next: (towers) => this.towers.set(towers), error: () => {} });
    const flatId = this.user()?.claim?.flatId;
    if (flatId != null) this.residency.ensureFlatLabels([flatId]);
  }

  protected chooseTower(towerId: number): void {
    if (this.towerId() === towerId) return;
    this.towerId.set(towerId);
    this.floor.set(null);
    this.flatId.set(null);
    this.flats.set([]);
    this.loadingFlats.set(true);
    this.residency.flatsInTower(towerId).subscribe({
      next: (flats) => {
        this.flats.set(flats);
        this.loadingFlats.set(false);
      },
      error: () => {
        this.loadingFlats.set(false);
        this.error.set('register.errorFlats');
      },
    });
  }

  protected chooseFloor(floor: number): void {
    this.floor.set(floor);
    this.flatId.set(null);
  }

  protected next(): void {
    this.error.set(null);
    this.direction.set('forward');
    this.step.set(this.steps()[Math.min(this.position(), this.steps().length - 1)]);
  }

  protected back(): void {
    this.error.set(null);
    this.direction.set('back');
    this.step.set(this.steps()[Math.max(this.position() - 2, 0)]);
  }

  protected send(): void {
    const flatId = this.flatId();
    const occupancy = this.occupancy();
    if (!this.nameValid() || this.sending()) return;
    if (!this.staff() && (flatId === null || occupancy === null)) return;
    this.sending.set(true);
    this.error.set(null);
    const registration = this.staff()
      ? { name: this.name(), occupancy: 'STAFF' as const }
      : { name: this.name(), flatId: flatId!, occupancy: occupancy! };
    this.session.register(registration).subscribe({
      next: () => {
        this.sending.set(false);
        // the sign-up is in; a failed opt-in can be redone from Profile
        if (this.whatsapp()) this.session.setWhatsAppUpdates(true, this.language.current()).subscribe({ error: () => {} });
      },
      error: (e: unknown) => {
        this.sending.set(false);
        const status = e instanceof HttpErrorResponse ? e.status : 0;
        this.error.set(status === 409 ? 'register.errorFlatFull' : status === 422 ? 'register.errorRefused' : 'register.errorGeneric');
      },
    });
  }

  /** Asks whether the admin has decided; an approved person goes straight in. */
  protected checkAgain(): void {
    this.checking.set(true);
    this.stillWaiting.set(false);
    this.session.renew().subscribe({
      next: (session) => {
        this.checking.set(false);
        if (session.user.status === 'ACTIVE') {
          void this.router.navigate(['/']);
        } else {
          this.stillWaiting.set(session.user.status === 'PENDING');
        }
      },
      error: () => this.checking.set(false),
    });
  }

  protected signOut(): void {
    this.session.signOut();
    void this.router.navigate(['/login']);
  }
}

import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { Flat } from '../../core/models';
import { People } from '../../core/people';
import { ResidencyApi } from '../../core/residency';
import { LanguageService } from '../../core/language';
import { Roles } from '../../core/roles';
import { SessionStore } from '../../core/session';
import { SocietyStore } from '../../core/society';
import { PersonTags } from '../../shared/person-tags';
import { LanguageSwitch } from '../../shared/language-switch';
import { HAS_COMPLAINTS, HAS_FEED } from '../../site';

/** Who is signed in, their flats and roles, the language, and the way out. */
@Component({
  selector: 'app-profile-page',
  imports: [TranslocoDirective, HlmButtonImports, LanguageSwitch, RouterLink, PersonTags],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ng-container *transloco="let t">
      <h1>{{ user()?.name ?? t('profile.title') }} @if (user(); as me) { <app-person-tags [userId]="me.id" /> }</h1>
      <dl class="facts ruled">
        <div><dt>{{ t('profile.phone') }}</dt><dd class="num">{{ user()?.phone }}</dd></div>
        <div>
          <dt>{{ t('profile.roles') }}</dt>
          <dd>
            @for (role of user()?.roles ?? []; track $index) {
              <span class="role">{{ t('role.' + role.role) }}</span>
            }
          </dd>
        </div>
        <div>
          <dt>{{ t('profile.flats') }}</dt>
          <dd>
            @for (flat of flats(); track flat.id) {
              <span class="flat num">{{ flat.label }}</span>
            } @empty {
              <span class="muted">{{ t('profile.noFlats') }}</span>
            }
          </dd>
        </div>
        <div><dt>{{ t('profile.language') }}</dt><dd><app-language-switch /></dd></div>
        @if (whatsappTexts; as w) {
          <div>
            <dt>{{ t(w.label) }}</dt>
            <dd class="whatsapp">
              <label class="switch">
                <input type="checkbox" role="switch" [checked]="user()?.whatsappUpdates === true" [disabled]="savingWhatsApp()"
                       (change)="turnWhatsApp($any($event.target))" />
                <span>{{ t(w.on) }}</span>
              </label>
              <span class="muted small">{{ t(w.explain) }}</span>
              @if (whatsAppFailed()) { <span class="error" role="alert">{{ t('errors.network') }}</span> }
            </dd>
          </div>
        }
      </dl>
      <a routerLink="/help" class="help">{{ t('help.link') }}</a>
      @if (manage().length > 0) {
        <nav class="manage" [attr.aria-label]="t('profile.manage')">
          <h2>{{ t('profile.manage') }}</h2>
          <ul class="ruled">
            @for (link of manage(); track link.path) {
              <li><a [routerLink]="link.path">{{ t(link.label) }}</a></li>
            }
          </ul>
        </nav>
      }
      <button hlmBtn variant="outline" size="lg" type="button" class="sign-out" (click)="signOut()">{{ t('profile.signOut') }}</button>
    </ng-container>
  `,
  styles: `
    :host { display: block; padding-top: var(--space-sm); }
    h1 { font-size: var(--text-2xl); margin-bottom: var(--space-lg); }
    .facts { margin: 0 0 var(--space-xl); }
    .facts > div { display: grid; gap: var(--space-2xs); padding-block: var(--space-sm); }
    dt { font-size: var(--text-sm); color: var(--color-ink-muted); }
    dd { margin: 0; display: flex; flex-wrap: wrap; gap: var(--space-xs); color: var(--color-ink); }
    .muted { color: var(--color-ink-muted); }
    .small { font-size: var(--text-sm); }
    .error { color: var(--color-error); }
    .whatsapp { flex-direction: column; align-items: flex-start; }
    .switch { display: inline-flex; align-items: center; gap: var(--space-xs); min-height: 44px; cursor: pointer; }
    .switch input { width: 44px; height: 26px; accent-color: var(--color-brand); cursor: pointer; }
    .sign-out { margin-top: var(--space-md); }
    .help { min-height: 48px; display: flex; width: fit-content; align-items: center; margin-bottom: var(--space-lg); color: var(--color-brand-deep); font-weight: 500; }
    .manage { margin-bottom: var(--space-xl); }
    .manage h2 { font-size: var(--text-lg); margin-bottom: var(--space-xs); }
    .manage ul { list-style: none; margin: 0; padding: 0; }
    .manage a { min-height: 48px; display: flex; align-items: center; color: var(--color-brand-deep); }
    @media (min-width: 48rem) { .facts > div { grid-template-columns: 12rem 1fr; align-items: center; } }
  `,
})
export default class ProfilePage {
  private readonly session = inject(SessionStore);
  private readonly router = inject(Router);
  protected readonly user = this.session.user;
  protected readonly flats = signal<Flat[]>([]);
  private readonly roles = inject(Roles);
  private readonly society = inject(SocietyStore);
  private readonly language = inject(LanguageService);
  /** Seva only: a compile-time constant, so the feed build drops these texts entirely. */
  protected readonly whatsappTexts = HAS_COMPLAINTS
    ? { label: 'profile.whatsapp', on: 'profile.whatsappOn', explain: 'profile.whatsappExplain' }
    : null;
  protected readonly savingWhatsApp = signal(false);
  protected readonly whatsAppFailed = signal(false);

  /** Admin tools that do not have a tab of their own, as far as the society's add-ons allow. */
  protected readonly manage = computed(() => {
    const complaints = HAS_COMPLAINTS && this.society.complaintsOn();
    const feed = HAS_FEED && this.society.feedOn();
    const links: { path: string; label: string }[] = [];
    if (feed && this.roles.isSocietyAdmin()) links.push({ path: '/feed/moderation', label: 'profile.links.moderation' });
    if (complaints && this.roles.isAdmin()) links.push({ path: '/staff', label: 'profile.links.staff' }, { path: '/shifts', label: 'profile.links.shifts' }, { path: '/staff-towers', label: 'profile.links.staffTowers' });
    if (this.roles.reviewsSignUps()) links.push({ path: '/signups', label: 'profile.links.signups' });
    if (this.roles.isPlatformOwner()) links.push({ path: '/residents', label: 'profile.links.residents' });
    if (HAS_COMPLAINTS && this.roles.isSocietyAdmin()) links.push({ path: '/tower-admins', label: 'profile.links.towerAdmins' }, { path: '/committee', label: 'profile.links.committee' });
    if (HAS_COMPLAINTS && (this.roles.isSocietyAdmin() || this.roles.isPlatformOwner())) links.push({ path: '/settings', label: 'profile.links.settings' });
    return links;
  });

  constructor() {
    const user = this.user();
    if (user) {
      if (user.status === 'ACTIVE') inject(People).ensure([user.id]);
      inject(ResidencyApi).flatsOf(user.id).subscribe({ next: (flats) => this.flats.set(flats), error: () => {} });
    }
  }

  protected turnWhatsApp(input: HTMLInputElement): void {
    this.savingWhatsApp.set(true);
    this.whatsAppFailed.set(false);
    this.session.setWhatsAppUpdates(input.checked, this.language.current()).subscribe({
      next: () => this.savingWhatsApp.set(false),
      error: () => {
        input.checked = !input.checked;
        this.savingWhatsApp.set(false);
        this.whatsAppFailed.set(true);
      },
    });
  }

  protected signOut(): void {
    this.session.signOut();
    void this.router.navigate(['/login']);
  }
}

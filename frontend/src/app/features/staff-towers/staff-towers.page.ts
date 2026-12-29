import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { forkJoin } from 'rxjs';
import { Tower } from '../../core/models';
import { People, StaffTowers } from '../../core/people';
import { ResidencyApi } from '../../core/residency';
import { Roles } from '../../core/roles';
import { ListState } from '../../shared/complaint-list';
import { PersonTags } from '../../shared/person-tags';

/** Admins change the towers staff work in: the society admin any of them, a tower admin only the towers they manage. */
@Component({
  selector: 'app-staff-towers-page',
  imports: [TranslocoDirective, RouterLink, HlmButtonImports, PersonTags],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ng-container *transloco="let t">
      <a routerLink="/profile" class="back">{{ t('settings.back') }}</a>
      <h1>{{ t('staffTowers.title') }}</h1>
      <p class="lead">{{ t(roles.isSocietyAdmin() ? 'staffTowers.lead' : 'staffTowers.leadTower') }}</p>
      @switch (state()) {
        @case ('loading') { <p class="muted" role="status">{{ t('committee.loading') }}</p> }
        @case ('error') {
          <div role="alert">
            <p>{{ t('committee.error') }}</p>
            <button hlmBtn variant="outline" size="lg" type="button" (click)="load()">{{ t('home.retry') }}</button>
          </div>
        }
        @default {
          @if (staff().length === 0) { <p class="muted">{{ t('staffTowers.nobody') }}</p> }
          <ul class="list" role="list">
            @for (member of staff(); track member.user.id) {
              <li>
                <div class="row">
                  <div class="who">
                    <p class="name">{{ member.user.name }}<app-person-tags [userId]="member.user.id" /></p>
                    <p class="muted">{{ member.towerIds.length ? codes(member) : t('signups.allTowers') }}</p>
                  </div>
                  @if (editing() !== member.user.id && mayChange(member)) {
                    <button hlmBtn variant="outline" size="lg" type="button" [disabled]="busy()" [attr.aria-label]="t('staffTowers.changeName', { name: member.user.name })" (click)="edit(member)">{{ t('staffTowers.change') }}</button>
                  }
                </div>
                @if (editing() === member.user.id) {
                  <fieldset class="towers">
                    <legend class="label">{{ t('signups.towersLabel') }}</legend>
                    <div class="chips">
                      @if (roles.isSocietyAdmin()) {
                        <button type="button" class="chip" [disabled]="busy()" [attr.aria-pressed]="all()" (click)="toggleAll()">{{ t('signups.allTowers') }}</button>
                      }
                      @if (!all()) {
                        @for (tower of towers(); track tower.id) {
                          <button type="button" class="chip" [disabled]="busy() || !roles.manages(tower.id)" [attr.aria-pressed]="picked().includes(tower.id)" (click)="toggle(tower.id)">
                            <span class="num">{{ tower.code }}</span> {{ tower.name }}
                          </button>
                        }
                      }
                    </div>
                  </fieldset>
                  <p class="muted">{{ t('staffTowers.help') }}</p>
                  <div class="buttons">
                    <button hlmBtn size="lg" type="button" [disabled]="busy() || !(all() || picked().length)" (click)="save(member)">{{ t('staffTowers.save') }}</button>
                    <button hlmBtn variant="ghost" size="lg" type="button" [disabled]="busy()" (click)="editing.set(null)">{{ t('towerAdmins.cancel') }}</button>
                  </div>
                  @if (failed()) { <p class="error" role="alert">{{ t('act.failed') }}</p> }
                }
              </li>
            }
          </ul>
        }
      }
    </ng-container>
  `,
  styles: `
    :host { display: block; padding-top: var(--space-xs); max-width: 46rem; }
    .back { min-height: 44px; display: inline-flex; align-items: center; color: var(--color-brand-deep); }
    h1 { font-size: var(--text-2xl); }
    p { margin: 0; }
    .lead { color: var(--color-ink-2); margin-bottom: var(--space-md); }
    .muted { color: var(--color-ink-2); }
    .error { color: var(--color-error); }
    .label { font-weight: 500; margin-bottom: var(--space-2xs); }
    .list { list-style: none; margin: 0; padding: 0; }
    .list li { padding-block: var(--space-xs); display: grid; gap: var(--space-xs); border-bottom: var(--rule-hair) solid var(--color-rule); }
    .row { display: flex; align-items: center; justify-content: space-between; gap: var(--space-sm); }
    .who { min-width: 0; }
    .name { font-weight: 500; overflow-wrap: anywhere; }
    .buttons { display: flex; flex-wrap: wrap; gap: var(--space-xs); }
    /* the same chips as on Sign-ups */
    .towers { border: 0; margin: 0; padding: 0; }
    .chips { display: flex; flex-wrap: wrap; gap: var(--space-xs); }
    .chip { min-height: 44px; padding-inline: var(--space-sm); border: var(--rule-hair) solid var(--color-ink-muted); border-radius: var(--radius-pill); background: var(--color-stock); color: var(--color-ink); cursor: pointer; white-space: nowrap; }
    .chip[aria-pressed='true'] { border-color: var(--color-brand); box-shadow: inset 0 0 0 1px var(--color-brand); background: color-mix(in oklab, var(--color-lime) 28%, var(--color-stock)); }
    .chip:disabled { opacity: 0.55; cursor: not-allowed; }
    .chip:focus-visible { outline: 2px solid var(--color-focus); outline-offset: 2px; }
  `,
})
export default class StaffTowersPage {
  private readonly people = inject(People);
  private readonly residency = inject(ResidencyApi);
  protected readonly roles = inject(Roles);

  protected readonly state = signal<ListState>('loading');
  protected readonly towers = signal<Tower[]>([]);
  protected readonly staff = signal<StaffTowers[]>([]);
  private readonly codeOf = computed(() => new Map(this.towers().map((t) => [t.id, t.code])));

  /** the staff member being changed, and what is picked for them */
  protected readonly editing = signal<number | null>(null);
  protected readonly all = signal(false);
  protected readonly picked = signal<number[]>([]);
  protected readonly busy = signal(false);
  protected readonly failed = signal(false);

  constructor() {
    this.load();
  }

  protected load(): void {
    this.state.set('loading');
    forkJoin([this.residency.towers(), this.people.staffTowers()]).subscribe({
      next: ([towers, staff]) => {
        this.towers.set(towers);
        this.staff.set(staff);
        this.state.set('ready');
      },
      error: () => this.state.set('error'),
    });
  }

  protected codes(member: StaffTowers): string {
    return member.towerIds.map((id) => this.codeOf().get(id) ?? id).sort().join(', ');
  }

  /** Someone who works in all towers is the society admin's to change. */
  protected mayChange(member: StaffTowers): boolean {
    return this.roles.isSocietyAdmin() || member.towerIds.length > 0;
  }

  protected edit(member: StaffTowers): void {
    this.failed.set(false);
    this.all.set(member.towerIds.length === 0);
    this.picked.set(member.towerIds);
    this.editing.set(member.user.id);
  }

  protected toggleAll(): void {
    this.all.update((all) => !all);
  }

  protected toggle(towerId: number): void {
    this.picked.update((now) => (now.includes(towerId) ? now.filter((id) => id !== towerId) : [...now, towerId]));
  }

  protected save(member: StaffTowers): void {
    this.busy.set(true);
    this.failed.set(false);
    this.people.setStaffTowers(member.user.id, this.all() ? [] : this.picked()).subscribe({
      next: (saved) => {
        this.staff.update((staff) => staff.map((s) => (s.user.id === saved.user.id ? saved : s)));
        this.busy.set(false);
        this.editing.set(null);
      },
      error: () => {
        this.busy.set(false);
        this.failed.set(true);
      },
    });
  }
}

import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { Flat, FlatMember, Tower } from '../../core/models';
import { People } from '../../core/people';
import { ResidencyApi } from '../../core/residency';
import { CommitteeTag } from '../../shared/committee-tag';
import { ListState } from '../../shared/complaint-list';

/** The server accepts at most this many residents per flat (Flat.MAX_MEMBERS). */
const MAX_RESIDENTS = 2;

/** For the platform owner: who registered from which flat, one tower at a time, and removing someone who moved out. */
@Component({
  selector: 'app-residents-page',
  imports: [TranslocoDirective, RouterLink, HlmButtonImports, CommitteeTag],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ng-container *transloco="let t">
      <a routerLink="/profile" class="back">{{ t('settings.back') }}</a>
      <h1>{{ t('residents.title') }}</h1>
      <p class="lead">{{ t('residents.lead') }}</p>
      <div class="chips" role="group" [attr.aria-label]="t('residents.tower')">
        @for (tower of towers(); track tower.id) {
          <button type="button" class="chip" [attr.aria-pressed]="towerId() === tower.id" (click)="choose(tower.id)">
            <span class="num">{{ tower.code }}</span> {{ tower.name }}
          </button>
        }
      </div>
      @switch (state()) {
        @case ('loading') { <p class="muted" role="status">{{ t('residents.loading') }}</p> }
        @case ('error') {
          <div role="alert">
            <p>{{ t('residents.error') }}</p>
            <button hlmBtn variant="outline" size="lg" type="button" (click)="load()">{{ t('home.retry') }}</button>
          </div>
        }
        @default {
          <p class="muted" role="status">{{ t('residents.summary', { flats: registered().length, all: flats().length, people: count() }) }}</p>
          <ul class="list ruled" role="list">
            @for (flat of registered(); track flat.id) {
              <li class="flat">
                <div class="head">
                  <h2 class="num">{{ flat.label }}</h2>
                  <span class="count" [class.over]="flat.members.length > max">
                    {{ t(flat.members.length > max ? 'residents.over' : 'residents.count', { n: flat.members.length, max }) }}
                  </span>
                </div>
                @for (member of flat.members; track member.userId) {
                  <div class="member">
                    <span class="name">{{ names()[member.userId] ?? '…' }} <span class="muted">({{ t('signups.' + member.type) }})</span> <app-committee-tag [userId]="member.userId" /></span>
                    @if (!confirming(flat, member)) {
                      <button hlmBtn variant="outline" size="lg" type="button" [disabled]="busy()" (click)="ask(flat, member)"
                              [attr.aria-label]="t('residents.removeName', { name: names()[member.userId] ?? '' })">{{ t('residents.remove') }}</button>
                    }
                  </div>
                  @if (confirming(flat, member)) {
                    <div class="confirm" role="group">
                      <p>{{ t('residents.confirm', { name: names()[member.userId] ?? '', flat: flat.label }) }}</p>
                      <div class="buttons">
                        <button hlmBtn variant="outline" size="lg" type="button" [disabled]="busy()" (click)="asked.set(null)">{{ t('act.keep') }}</button>
                        <button hlmBtn variant="destructive" size="lg" type="button" [disabled]="busy()" (click)="remove(flat, member)">{{ t('residents.remove') }}</button>
                      </div>
                      @if (failed()) { <p class="error" role="alert">{{ t('act.failed') }}</p> }
                    </div>
                  }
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
    h2 { font-size: var(--text-lg); }
    .lead { color: var(--color-ink-2); margin-bottom: var(--space-md); }
    .muted { color: var(--color-ink-2); }
    .chips { display: flex; flex-wrap: wrap; gap: var(--space-xs); margin-bottom: var(--space-md); }
    .chip {
      min-height: 44px;
      padding-inline: var(--space-sm);
      border: var(--rule-hair) solid var(--color-ink-muted);
      border-radius: var(--radius-pill);
      background: var(--color-stock);
      color: var(--color-ink);
      cursor: pointer;
      white-space: nowrap;
      transition: background-color var(--dur-short) var(--ease-out), border-color var(--dur-short) var(--ease-out), transform var(--dur-micro) var(--ease-out);
    }
    .chip[aria-pressed='true'] { border-color: var(--color-brand); box-shadow: inset 0 0 0 1px var(--color-brand); background: color-mix(in oklab, var(--color-lime) 28%, var(--color-stock)); }
    .chip:active { transform: scale(0.97); }
    .chip:focus-visible { outline: 2px solid var(--color-focus); outline-offset: 2px; }
    .list { list-style: none; margin: var(--space-sm) 0 0; padding: 0; }
    .flat { padding-block: var(--space-md); display: grid; gap: var(--space-xs); }
    .head, .member { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--space-xs) var(--space-sm); }
    .name { overflow-wrap: anywhere; min-width: 0; }
    .count { font-size: var(--text-sm); color: var(--color-ink-2); }
    .count.over { color: var(--color-error); font-weight: 600; }
    .confirm { display: grid; gap: var(--space-sm); }
    .buttons { display: flex; flex-wrap: wrap; gap: var(--space-sm); }
    .error { color: var(--color-error); }
  `,
})
export default class ResidentsPage {
  private readonly residency = inject(ResidencyApi);
  private readonly people = inject(People);
  protected readonly names = this.people.names;
  protected readonly max = MAX_RESIDENTS;

  protected readonly towers = signal<Tower[]>([]);
  protected readonly towerId = signal<number | null>(null);
  protected readonly state = signal<ListState>('loading');
  protected readonly flats = signal<Flat[]>([]);
  protected readonly registered = computed(() => this.flats().filter((f) => f.members.length > 0));
  protected readonly count = computed(() => this.flats().reduce((n, f) => n + f.members.length, 0));
  protected readonly asked = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly failed = signal(false);

  constructor() {
    this.load();
  }

  protected choose(towerId: number): void {
    this.towerId.set(towerId);
    this.asked.set(null);
    this.load();
  }

  protected load(): void {
    this.state.set('loading');
    const towerId = this.towerId();
    if (towerId === null) {
      this.residency.towers().subscribe({
        next: (towers) => {
          this.towers.set(towers);
          if (towers.length > 0) this.choose(towers[0].id);
          else this.state.set('ready');
        },
        error: () => this.state.set('error'),
      });
      return;
    }
    this.residency.flatsInTower(towerId).subscribe({
      next: (flats) => {
        if (this.towerId() !== towerId) return; // another tower was picked meanwhile
        this.people.ensure(flats.flatMap((f) => f.members.map((m) => m.userId)));
        this.flats.set(flats);
        this.state.set('ready');
      },
      error: () => {
        if (this.towerId() === towerId) this.state.set('error');
      },
    });
  }

  protected confirming(flat: Flat, member: FlatMember): boolean {
    return this.asked() === `${flat.id}-${member.userId}`;
  }

  protected ask(flat: Flat, member: FlatMember): void {
    this.failed.set(false);
    this.asked.set(`${flat.id}-${member.userId}`);
  }

  protected remove(flat: Flat, member: FlatMember): void {
    this.busy.set(true);
    this.failed.set(false);
    this.residency.removeMember(flat.id, member.userId).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.asked.set(null);
        this.flats.update((flats) => flats.map((f) => (f.id === updated.id ? updated : f)));
      },
      error: () => {
        this.busy.set(false);
        this.failed.set(true);
      },
    });
  }
}

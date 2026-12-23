import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { COMMITTEE_TITLES, CommitteeTitle, People, Person } from '../../core/people';
import { ResidencyApi } from '../../core/residency';
import { CommitteeTag } from '../../shared/committee-tag';
import { ListState } from '../../shared/complaint-list';

const MAX_FOUND = 10;

/** The society admin says who is chairman, secretary, treasurer or committee member. It is only a label. */
@Component({
  selector: 'app-committee-page',
  imports: [TranslocoDirective, RouterLink, HlmButtonImports, CommitteeTag],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ng-container *transloco="let t">
      <a routerLink="/profile" class="back">{{ t('settings.back') }}</a>
      <h1>{{ t('committee.title') }}</h1>
      <p class="lead">{{ t('committee.lead') }}</p>
      @switch (state()) {
        @case ('loading') { <p class="muted" role="status">{{ t('committee.loading') }}</p> }
        @case ('error') {
          <div role="alert">
            <p>{{ t('committee.error') }}</p>
            <button hlmBtn variant="outline" size="lg" type="button" (click)="load()">{{ t('home.retry') }}</button>
          </div>
        }
        @default {
          <label class="label" for="find">{{ t('committee.find') }}</label>
          <input id="find" type="search" class="field" autocomplete="off" [value]="search()" (input)="search.set($any($event.target).value)" />
          @if (search().trim() && shown().length === 0) { <p class="muted" role="status">{{ t('committee.nobody') }}</p> }
          @if (!search().trim() && shown().length === 0) { <p class="muted">{{ t('committee.empty') }}</p> }
          <ul class="list ruled" role="list">
            @for (person of shown(); track person.id) {
              <li>
                <button type="button" class="person" [attr.aria-expanded]="chosen() === person.id" (click)="choose(person)">
                  <span class="name">{{ person.name }}</span> <app-committee-tag [userId]="person.id" />
                </button>
                @if (chosen() === person.id) {
                  @if (flats()) { <p class="muted num">{{ flats() }}</p> }
                  <div class="buttons" role="group" [attr.aria-label]="person.name">
                    @for (title of titles; track title) {
                      <button hlmBtn size="lg" type="button" [variant]="committee()[person.id] === title ? 'default' : 'outline'"
                              [attr.aria-pressed]="committee()[person.id] === title" [disabled]="busy()" (click)="set(person, title)">{{ t('committeeTitle.' + title) }}</button>
                    }
                    @if (committee()[person.id]) {
                      <button hlmBtn variant="ghost" size="lg" type="button" [disabled]="busy()" (click)="set(person, null)">{{ t('committee.none') }}</button>
                    }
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
    .lead { color: var(--color-ink-2); margin-bottom: var(--space-md); }
    .muted { color: var(--color-ink-2); }
    .label { display: block; font-weight: 500; margin-bottom: var(--space-2xs); }
    .field { width: 100%; min-height: 48px; padding-inline: var(--space-sm); border: var(--rule-hair) solid var(--color-ink-muted); border-radius: var(--radius-input, 8px); background: var(--color-stock); color: var(--color-ink); font: inherit; }
    .list { list-style: none; margin: var(--space-sm) 0 0; padding: 0; }
    .list li { padding-block: var(--space-xs); display: grid; gap: var(--space-xs); }
    .person { min-height: 44px; display: flex; flex-wrap: wrap; align-items: center; gap: var(--space-xs); text-align: start; background: none; border: 0; padding: 0; color: var(--color-ink); font: inherit; cursor: pointer; }
    .person:focus-visible, .field:focus-visible { outline: 2px solid var(--color-focus); outline-offset: 2px; }
    .name { overflow-wrap: anywhere; min-width: 0; }
    .buttons { display: flex; flex-wrap: wrap; gap: var(--space-xs); }
    .error { color: var(--color-error); }
  `,
})
export default class CommitteePage {
  private readonly people = inject(People);
  private readonly residency = inject(ResidencyApi);
  protected readonly committee = this.people.committee;
  protected readonly titles = COMMITTEE_TITLES;

  protected readonly state = signal<ListState>('loading');
  private readonly residents = signal<Person[]>([]);
  protected readonly search = signal('');
  protected readonly chosen = signal<number | null>(null);
  /** the chosen person's flats: two residents can have the same name */
  protected readonly flats = signal('');
  protected readonly busy = signal(false);
  protected readonly failed = signal(false);

  /** Without a search: who is on the committee, highest title first. */
  protected readonly shown = computed(() => {
    const words = this.search().trim().toLocaleLowerCase();
    if (words) return this.residents().filter((p) => p.name.toLocaleLowerCase().includes(words)).slice(0, MAX_FOUND);
    const rank = (p: Person) => COMMITTEE_TITLES.indexOf(this.committee()[p.id]!);
    return this.residents().filter((p) => this.committee()[p.id]).sort((a, b) => rank(a) - rank(b));
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.state.set('loading');
    this.people.withRole('RESIDENT').subscribe({
      next: (residents) => {
        this.residents.set(residents);
        this.state.set('ready');
      },
      error: () => this.state.set('error'),
    });
  }

  protected choose(person: Person): void {
    this.failed.set(false);
    this.flats.set('');
    if (this.chosen() === person.id) {
      this.chosen.set(null);
      return;
    }
    this.chosen.set(person.id);
    this.residency.flatsOf(person.id).subscribe({
      next: (flats) => {
        if (this.chosen() === person.id) this.flats.set(flats.map((f) => f.label).join(', '));
      },
      error: () => {},
    });
  }

  protected set(person: Person, title: CommitteeTitle | null): void {
    this.busy.set(true);
    this.failed.set(false);
    this.people.setCommitteeTitle(person.id, title).subscribe({
      next: () => this.busy.set(false),
      error: () => {
        this.busy.set(false);
        this.failed.set(true);
      },
    });
  }
}

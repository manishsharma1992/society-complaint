import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { Observable, Subject, catchError, forkJoin, map, of, switchMap, timer } from 'rxjs';
import { COMMITTEE_TITLES, CommitteeTitle, People, Person, TRADES, Tag, Trade } from '../../core/people';
import { ResidencyApi } from '../../core/residency';
import { PersonTags } from '../../shared/person-tags';
import { ListState } from '../../shared/complaint-list';

/** Wait this long after the last letter before asking the server. */
const TYPING_PAUSE = 250;

/** The society admin says who is on the committee and what each staff member does. Both are only labels. */
@Component({
  selector: 'app-committee-page',
  imports: [TranslocoDirective, RouterLink, HlmButtonImports, PersonTags],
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
          <h2>{{ t('committee.committee') }}</h2>
          <label class="label" for="find">{{ t('committee.find') }}</label>
          <input id="find" type="search" class="field" autocomplete="off" [value]="search()" (input)="find($any($event.target).value)" />
          @if (searchFailed()) { <p class="error" role="alert">{{ t('committee.error') }}</p> }
          @if (search().trim() && found()?.length === 0) { <p class="muted" role="status">{{ t('committee.nobody') }}</p> }
          @if (!search().trim() && shown().length === 0) { <p class="muted">{{ t('committee.empty') }}</p> }
          <ul class="list ruled" role="list">
            @for (person of shown(); track person.id) {
              <li>
                <button type="button" class="person" [attr.aria-expanded]="chosen() === person.id" (click)="choose(person)">
                  <span class="name">{{ person.name }}</span> <app-person-tags [userId]="person.id" />
                </button>
                @if (chosen() === person.id) {
                  @if (flats()) { <p class="muted num">{{ flats() }}</p> }
                  <div class="buttons" role="group" [attr.aria-label]="person.name">
                    @for (title of titles; track title) {
                      <button hlmBtn size="lg" type="button" [variant]="has(person, title) ? 'default' : 'outline'"
                              [attr.aria-pressed]="has(person, title)" [disabled]="busy()" (click)="set(person, title)">{{ t('tag.' + title) }}</button>
                    }
                    @if (titleOf(person)) {
                      <button hlmBtn variant="ghost" size="lg" type="button" [disabled]="busy()" (click)="set(person, null)">{{ t('committee.none') }}</button>
                    }
                  </div>
                  @if (failed()) { <p class="error" role="alert">{{ t('act.failed') }}</p> }
                }
              </li>
            }
          </ul>
          <h2 class="next">{{ t('committee.staff') }}</h2>
          @if (staff().length === 0) { <p class="muted">{{ t('committee.noStaff') }}</p> }
          <ul class="list ruled" role="list">
            @for (person of staff(); track person.id) {
              <li>
                <button type="button" class="person" [attr.aria-expanded]="chosenStaff() === person.id" (click)="chooseStaff(person)">
                  <span class="name">{{ person.name }}</span> <app-person-tags [userId]="person.id" />
                </button>
                @if (chosenStaff() === person.id) {
                  <div class="buttons" role="group" [attr.aria-label]="person.name">
                    @for (trade of trades; track trade) {
                      <button hlmBtn size="lg" type="button" [variant]="has(person, trade) ? 'default' : 'outline'"
                              [attr.aria-pressed]="has(person, trade)" [disabled]="busy()" (click)="setTrade(person, trade)">{{ t('tag.' + trade) }}</button>
                    }
                    @if (tradeOf(person)) {
                      <button hlmBtn variant="ghost" size="lg" type="button" [disabled]="busy()" (click)="setTrade(person, null)">{{ t('committee.none') }}</button>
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
    h2 { font-size: var(--text-lg); margin-bottom: var(--space-xs); }
    .next { margin-top: var(--space-xl); }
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
  protected readonly titles = COMMITTEE_TITLES;
  protected readonly trades = TRADES;

  protected readonly state = signal<ListState>('loading');
  private readonly members = signal<Person[]>([]);
  protected readonly staff = signal<Person[]>([]);
  protected readonly chosenStaff = signal<number | null>(null);
  protected readonly search = signal('');
  private readonly searches = new Subject<string>();
  /** what the server found for the search; null until it has answered */
  protected readonly found = signal<Person[] | null>(null);
  protected readonly searchFailed = signal(false);
  protected readonly chosen = signal<number | null>(null);
  /** the chosen person's flats: two residents can have the same name */
  protected readonly flats = signal('');
  protected readonly busy = signal(false);
  protected readonly failed = signal(false);

  /** Without a search: who is on the committee, highest title first. */
  protected readonly shown = computed(() => {
    if (this.search().trim()) return this.found() ?? [];
    const rank = (p: Person) => COMMITTEE_TITLES.indexOf(this.titleOf(p)!);
    return this.members().filter((p) => this.titleOf(p)).sort((a, b) => rank(a) - rank(b));
  });

  constructor() {
    this.searches
      .pipe(
        // a newer letter drops the answer to an older one
        switchMap((name) =>
          name
            ? timer(TYPING_PAUSE).pipe(
                switchMap(() => this.people.findResidents(name)),
                map((people) => ({ people, failed: false })),
                catchError(() => of({ people: null, failed: true })),
              )
            : of({ people: null, failed: false }),
        ),
        takeUntilDestroyed(),
      )
      .subscribe(({ people, failed }) => {
        this.found.set(people);
        this.searchFailed.set(failed);
      });
    this.load();
  }

  protected load(): void {
    this.state.set('loading');
    forkJoin([this.people.committeeMembers(), this.people.withRole()]).subscribe({
      next: ([members, staff]) => {
        this.members.set(members);
        this.staff.set(staff);
        this.state.set('ready');
      },
      error: () => this.state.set('error'),
    });
  }

  protected find(text: string): void {
    this.search.set(text);
    this.searches.next(text.trim());
  }

  protected has(person: Person, tag: Tag): boolean {
    return this.people.tags()[person.id]?.includes(tag) ?? false;
  }

  protected titleOf(person: Person): CommitteeTitle | undefined {
    return COMMITTEE_TITLES.find((title) => this.has(person, title));
  }

  protected tradeOf(person: Person): Trade | undefined {
    return TRADES.find((trade) => this.has(person, trade));
  }

  protected chooseStaff(person: Person): void {
    this.failed.set(false);
    this.chosen.set(null);
    this.chosenStaff.set(this.chosenStaff() === person.id ? null : person.id);
  }

  protected choose(person: Person): void {
    this.failed.set(false);
    this.chosenStaff.set(null);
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
    this.save(this.people.setCommitteeTitle(person.id, title), (saved) =>
      this.members.update((all) => [...all.filter((p) => p.id !== saved.id), saved]),
    );
  }

  protected setTrade(person: Person, trade: Trade | null): void {
    this.save(this.people.setTrade(person.id, trade));
  }

  private save(request: Observable<Person>, then: (saved: Person) => void = () => {}): void {
    this.busy.set(true);
    this.failed.set(false);
    request.subscribe({
      next: (saved) => {
        this.busy.set(false);
        then(saved);
      },
      error: () => {
        this.busy.set(false);
        this.failed.set(true);
      },
    });
  }
}

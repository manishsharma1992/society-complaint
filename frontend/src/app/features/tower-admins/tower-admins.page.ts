import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { Observable, Subject, catchError, forkJoin, map, of, switchMap, timer } from 'rxjs';
import { People, Person, TowerAdmin } from '../../core/people';
import { Tower } from '../../core/models';
import { ResidencyApi } from '../../core/residency';
import { ListState } from '../../shared/complaint-list';
import { PersonTags } from '../../shared/person-tags';

/** Wait this long after the last letter before asking the server. */
const TYPING_PAUSE = 250;

/** The society admin chooses who manages which tower. Unlike the tags, this is a role: it gives access. */
@Component({
  selector: 'app-tower-admins-page',
  imports: [TranslocoDirective, RouterLink, HlmButtonImports, PersonTags],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ng-container *transloco="let t">
      <a routerLink="/profile" class="back">{{ t('settings.back') }}</a>
      <h1>{{ t('towerAdmins.title') }}</h1>
      <p class="lead">{{ t('towerAdmins.lead') }}</p>
      @switch (state()) {
        @case ('loading') { <p class="muted" role="status">{{ t('committee.loading') }}</p> }
        @case ('error') {
          <div role="alert">
            <p>{{ t('committee.error') }}</p>
            <button hlmBtn variant="outline" size="lg" type="button" (click)="load()">{{ t('home.retry') }}</button>
          </div>
        }
        @default {
          <label class="label" for="tower">{{ t('report.tower') }}</label>
          <select id="tower" class="field" (change)="chooseTower($any($event.target).value)">
            @for (tower of towers(); track tower.id) {
              <option [value]="tower.id" [selected]="tower.id === towerId()">{{ tower.code }} · {{ tower.name }} ({{ countOf(tower.id) }})</option>
            }
          </select>

          <h2>{{ t('towerAdmins.now') }}</h2>
          @if (here().length === 0) { <p class="muted">{{ t('towerAdmins.nobody') }}</p> }
          <ul class="list" role="list">
            @for (admin of here(); track admin.user.id) {
              <li>
                <div class="row">
                  <p class="name">{{ admin.user.name }}<app-person-tags [userId]="admin.user.id" /></p>
                  @if (asking() !== admin.user.id) {
                    <button hlmBtn variant="outline" size="lg" type="button" [attr.aria-label]="t('towerAdmins.removeName', { name: admin.user.name })" (click)="ask(admin.user.id)">{{ t('towerAdmins.remove') }}</button>
                  }
                </div>
                @if (asking() === admin.user.id) {
                  <p>{{ t('towerAdmins.confirmRemove', { name: admin.user.name, tower: towerName() }) }}</p>
                  <div class="buttons">
                    <button hlmBtn variant="destructive" size="lg" type="button" [disabled]="busy()" (click)="remove(admin.user)">{{ t('towerAdmins.remove') }}</button>
                    <button hlmBtn variant="ghost" size="lg" type="button" [disabled]="busy()" (click)="ask(null)">{{ t('towerAdmins.cancel') }}</button>
                  </div>
                }
              </li>
            }
          </ul>

          <h2>{{ t('towerAdmins.add') }}</h2>
          <label class="label" for="find">{{ t('towerAdmins.find') }}</label>
          <input id="find" type="search" class="field" autocomplete="off" [value]="search()" (input)="find($any($event.target).value)" />
          @if (searchFailed()) { <p class="error" role="alert">{{ t('committee.error') }}</p> }
          @if (search().trim() && found()?.length === 0) { <p class="muted" role="status">{{ t('towerAdmins.notFound') }}</p> }
          <ul class="list" role="list">
            @for (person of candidates(); track person.id) {
              <li>
                <div class="row">
                  <p class="name">{{ person.name }}<app-person-tags [userId]="person.id" /></p>
                  @if (asking() !== person.id) {
                    <button hlmBtn variant="outline" size="lg" type="button" [attr.aria-label]="t('towerAdmins.chooseName', { name: person.name })" (click)="ask(person.id)">{{ t('towerAdmins.choose') }}</button>
                  }
                </div>
                @if (asking() === person.id) {
                  <p>{{ t('towerAdmins.confirmAdd', { name: person.name, tower: towerName() }) }}</p>
                  <div class="buttons">
                    <button hlmBtn size="lg" type="button" [disabled]="busy()" (click)="add(person)">{{ t('towerAdmins.make') }}</button>
                    <button hlmBtn variant="ghost" size="lg" type="button" [disabled]="busy()" (click)="ask(null)">{{ t('towerAdmins.cancel') }}</button>
                  </div>
                }
              </li>
            }
          </ul>
          @if (failed()) { <p class="error" role="alert">{{ t('act.failed') }}</p> }
        }
      }
    </ng-container>
  `,
  styles: `
    :host { display: block; padding-top: var(--space-xs); max-width: 46rem; }
    .back { min-height: 44px; display: inline-flex; align-items: center; color: var(--color-brand-deep); }
    h1 { font-size: var(--text-2xl); }
    h2 { font-size: var(--text-lg); margin: var(--space-lg) 0 var(--space-xs); }
    p { margin: 0; }
    .lead { color: var(--color-ink-2); margin-bottom: var(--space-md); }
    .muted { color: var(--color-ink-2); }
    .error { color: var(--color-error); margin-top: var(--space-xs); }
    .label { display: block; font-weight: 500; margin-bottom: var(--space-2xs); }
    .field { width: 100%; min-height: 48px; padding-inline: var(--space-sm); border: var(--rule-hair) solid var(--color-ink-muted); border-radius: var(--radius-input, 8px); background: var(--color-stock); color: var(--color-ink); font: inherit; }
    .list { list-style: none; margin: 0; padding: 0; }
    .list li { padding-block: var(--space-xs); display: grid; gap: var(--space-xs); border-bottom: var(--rule-hair) solid var(--color-rule); }
    .row { display: flex; align-items: center; justify-content: space-between; gap: var(--space-sm); }
    .name { font-weight: 500; min-width: 0; overflow-wrap: anywhere; }
    .buttons { display: flex; flex-wrap: wrap; gap: var(--space-xs); }
  `,
})
export default class TowerAdminsPage {
  private readonly people = inject(People);
  private readonly residency = inject(ResidencyApi);
  private readonly typed = new Subject<string>();

  protected readonly state = signal<ListState>('loading');
  protected readonly towers = signal<Tower[]>([]);
  protected readonly towerId = signal<number | null>(null);
  private readonly admins = signal<TowerAdmin[]>([]);
  protected readonly search = signal('');
  protected readonly found = signal<Person[] | null>(null);
  protected readonly searchFailed = signal(false);
  /** the person whose "are you sure" is open */
  protected readonly asking = signal<number | null>(null);
  protected readonly busy = signal(false);
  protected readonly failed = signal(false);

  protected readonly here = computed(() => this.admins().filter((a) => a.towerId === this.towerId()));
  protected readonly candidates = computed(() => (this.found() ?? []).filter((p) => !this.here().some((a) => a.user.id === p.id)));
  protected readonly towerName = computed(() => {
    const tower = this.towers().find((one) => one.id === this.towerId());
    return tower ? `${tower.code} ${tower.name}` : '';
  });

  constructor() {
    this.typed
      .pipe(
        switchMap((name) =>
          name.trim()
            ? timer(TYPING_PAUSE).pipe(
                switchMap(() => forkJoin([this.people.findByName(name.trim()), this.people.findByName(name.trim(), 'STAFF')])),
                map(([residents, staff]) => [...residents, ...staff.filter((s) => !residents.some((r) => r.id === s.id))]),
                catchError(() => {
                  this.searchFailed.set(true);
                  return of(null);
                }),
              )
            : of(null),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((found) => this.found.set(found));
    this.load();
  }

  protected load(): void {
    this.state.set('loading');
    forkJoin([this.residency.towers(), this.people.towerAdmins()]).subscribe({
      next: ([towers, admins]) => {
        this.towers.set(towers);
        this.towerId.set(admins[0]?.towerId ?? towers[0]?.id ?? null);
        this.admins.set(admins);
        this.state.set('ready');
      },
      error: () => this.state.set('error'),
    });
  }

  protected countOf(towerId: number): number {
    return this.admins().filter((a) => a.towerId === towerId).length;
  }

  protected chooseTower(value: string): void {
    this.towerId.set(Number(value));
    this.ask(null);
  }

  protected find(name: string): void {
    this.search.set(name);
    this.searchFailed.set(false);
    this.ask(null);
    this.typed.next(name);
  }

  protected ask(userId: number | null): void {
    this.failed.set(false);
    this.asking.set(userId);
  }

  protected add(person: Person): void {
    this.save(this.people.makeTowerAdmin(person.id, this.towerId()!));
  }

  protected remove(person: Person): void {
    this.save(this.people.removeTowerAdmin(person.id, this.towerId()!));
  }

  /** Reads the list again afterwards, which also refreshes the tags of whoever is still on it. */
  private save(request: Observable<unknown>): void {
    this.busy.set(true);
    this.failed.set(false);
    request.pipe(switchMap(() => this.people.towerAdmins())).subscribe({
      next: (admins) => {
        this.admins.set(admins);
        this.busy.set(false);
        this.asking.set(null);
        this.search.set('');
        this.found.set(null);
      },
      error: () => {
        this.busy.set(false);
        this.failed.set(true);
      },
    });
  }
}

import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { ComplaintsApi, WorkRating } from '../../core/complaints';
import { StaffRatings } from '../../core/staff-ratings';

/** Asks whoever raised a resolved complaint how well it was done; shows them and the admins what they said. */
@Component({
  selector: 'app-rate-work',
  imports: [TranslocoDirective, HlmButtonImports],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ng-container *transloco="let t">
      @if (rating(); as r) {
        @if (r.mayRate && (editing() || r.stars === null)) {
          <form class="box stock" (submit)="$event.preventDefault(); save()">
            <fieldset>
              <legend>{{ t('rating.question') }}</legend>
              <div class="pick">
                @for (n of scale; track n) {
                  <label [class.on]="n <= stars()">
                    <input class="visually-hidden" type="radio" name="stars" [value]="n" [checked]="stars() === n" (change)="stars.set(n)" />
                    <span aria-hidden="true">{{ n <= stars() ? '★' : '☆' }}</span>
                    <span class="visually-hidden">{{ n }}, {{ t('rating.word.' + n) }}</span>
                  </label>
                }
                <span class="word" aria-hidden="true">{{ stars() ? t('rating.word.' + stars()) : '' }}</span>
              </div>
            </fieldset>
            <label class="label" for="rating-comment">{{ t('rating.commentLabel') }}</label>
            <textarea id="rating-comment" class="field" rows="2" maxlength="500" [value]="comment()" (input)="comment.set($any($event.target).value)" aria-describedby="rating-help"></textarea>
            <p class="help" id="rating-help">{{ t('rating.whoSees') }}</p>
            @if (failed()) { <p class="error" role="alert">{{ t('act.failed') }}</p> }
            <button hlmBtn size="xl" type="submit" class="w-full" [disabled]="!stars() || saving()">{{ t('rating.save') }}</button>
          </form>
        } @else if (r.stars !== null) {
          <section class="box stock" aria-labelledby="rating-title">
            <h2 id="rating-title">{{ t(mine() ? 'rating.yours' : 'rating.theirs') }}</h2>
            <p role="status"><span class="given" aria-hidden="true">{{ '★'.repeat(r.stars) + '☆'.repeat(5 - r.stars) }}</span> {{ t('rating.outOf', { stars: r.stars }) }}, {{ t('rating.word.' + r.stars) }}</p>
            @if (r.comment) { <p class="said">{{ r.comment }}</p> }
            @if (r.mayRate) {
              <button hlmBtn variant="outline" size="lg" type="button" (click)="editing.set(true)">{{ t('rating.change') }}</button>
            }
          </section>
        }
      }
    </ng-container>
  `,
  styles: `
    .box { padding: var(--space-md); display: grid; gap: var(--space-sm); justify-items: start; }
    fieldset { margin: 0; padding: 0; border: 0; min-width: 0; }
    h2, legend { margin: 0; padding: 0; font-family: var(--font-display); font-weight: var(--serif-small); font-size: var(--text-lg); line-height: 1.25; color: var(--color-ink); }
    .pick { display: flex; flex-wrap: wrap; align-items: center; margin-inline-start: calc(-1 * var(--space-xs)); }
    .pick label { position: relative; display: grid; place-items: center; width: 48px; height: 48px; font-size: 2rem; line-height: 1; color: var(--color-ink-muted); cursor: pointer; border-radius: var(--radius-pill); }
    .pick label.on, .given { color: var(--color-brand); }
    .pick label:focus-within { outline: 2px solid var(--color-focus); outline-offset: -2px; }
    .word { padding-inline-start: var(--space-xs); color: var(--color-ink-2); }
    .field { width: 100%; }
    .help { font-size: var(--text-sm); color: var(--color-ink-muted); }
    .error { color: var(--color-error); }
    .said { overflow-wrap: anywhere; white-space: pre-line; color: var(--color-ink-2); }
  `,
})
export class RateWork {
  readonly complaintId = input.required<number>();
  /** The viewer raised the complaint; otherwise they manage it. */
  readonly mine = input.required<boolean>();

  private readonly api = inject(ComplaintsApi);
  private readonly averages = inject(StaffRatings);
  protected readonly scale = [1, 2, 3, 4, 5];
  protected readonly rating = signal<WorkRating | null>(null);
  protected readonly editing = signal(false);
  protected readonly stars = signal(0);
  protected readonly comment = signal('');
  protected readonly saving = signal(false);
  protected readonly failed = signal(false);

  constructor() {
    effect(() => {
      this.rating.set(null);
      this.api.rating(this.complaintId()).subscribe({ next: (r) => this.show(r), error: () => {} });
    });
  }

  protected save(): void {
    if (!this.stars() || this.saving()) return;
    this.saving.set(true);
    this.failed.set(false);
    this.api.rate(this.complaintId(), this.stars(), this.comment().trim() || null).subscribe({
      next: (r) => {
        this.saving.set(false);
        this.show(r);
        this.averages.refresh();
      },
      error: () => {
        this.saving.set(false);
        this.failed.set(true);
      },
    });
  }

  private show(rating: WorkRating): void {
    this.rating.set(rating);
    this.stars.set(rating.stars ?? 0);
    this.comment.set(rating.comment ?? '');
    this.editing.set(false);
  }
}

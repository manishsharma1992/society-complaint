import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslocoDirective } from '@jsverse/transloco';
import { StaffRatings } from '../core/staff-ratings';

/** "★ 4.5 (12)" beside a staff member's name: residents' average; nothing until enough people have rated them. */
@Component({
  selector: 'app-staff-stars',
  imports: [TranslocoDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<ng-container *transloco="let t">@if (rating(); as r) {&ngsp;<span class="stars"><span aria-hidden="true">★ {{ average() }} ({{ r.ratings }})</span><span class="visually-hidden">{{ t('rating.average', { stars: average(), count: r.ratings }) }}</span></span> }</ng-container>`,
  styles: `
    :host { word-spacing: var(--space-2xs); }
    .stars { display: inline-block; word-spacing: normal; font: 500 var(--text-sm)/1.5 var(--font-body); letter-spacing: normal; vertical-align: middle; white-space: nowrap; color: var(--color-ink-2); }
  `,
})
export class StaffStars {
  readonly userId = input.required<number>();
  private readonly ratings = inject(StaffRatings);
  protected readonly rating = computed(() => this.ratings.byStaff()[this.userId()]);
  protected readonly average = computed(() => oneDecimal(this.rating().averageStars));
}

/** 4.44 -> "4.4", 5 -> "5" */
export function oneDecimal(stars: number): string {
  return String(Math.round(stars * 10) / 10);
}

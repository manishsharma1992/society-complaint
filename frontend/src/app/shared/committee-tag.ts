import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslocoDirective } from '@jsverse/transloco';
import { People } from '../core/people';

/** "Chairman", "Secretary", ... in its own colour, beside a committee member's name; nothing for everyone else. */
@Component({
  selector: 'app-committee-tag',
  imports: [TranslocoDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<ng-container *transloco="let t">@if (title(); as title) { <span class="tag" [attr.data-title]="title">{{ t('committeeTitle.' + title) }}</span> }</ng-container>`,
  styles: `
    .tag { display: inline-block; margin-inline-start: var(--space-xs); padding: 0 var(--space-xs); border-radius: var(--radius-pill); font: 500 var(--text-sm)/1.5 var(--font-body); letter-spacing: normal; vertical-align: middle; white-space: nowrap; color: var(--color-stock); background: var(--color-tag-member); }
    .tag[data-title='CHAIRMAN'] { background: var(--color-tag-chairman); }
    .tag[data-title='SECRETARY'] { background: var(--color-tag-secretary); }
    .tag[data-title='TREASURER'] { background: var(--color-tag-treasurer); }
  `,
})
export class CommitteeTag {
  readonly userId = input.required<number>();
  private readonly people = inject(People);
  protected readonly title = computed(() => this.people.committee()[this.userId()] ?? null);
}

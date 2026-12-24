import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslocoDirective } from '@jsverse/transloco';
import { People } from '../core/people';

/** "Society admin", "Tower admin", "Chairman", "Plumber", ... each in its own colour, beside a name; nothing for most people. */
@Component({
  selector: 'app-person-tags',
  imports: [TranslocoDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<ng-container *transloco="let t">@for (tag of tags(); track tag) { <span class="tag" [attr.data-tag]="tag">{{ t('tag.' + tag) }}</span> }</ng-container>`,
  styles: `
    .tag { display: inline-block; margin-inline-start: var(--space-xs); padding: 0 var(--space-xs); border-radius: var(--radius-pill); font: 500 var(--text-sm)/1.5 var(--font-body); letter-spacing: normal; vertical-align: middle; white-space: nowrap; color: var(--color-stock); background: var(--color-tag-member); }
    .tag[data-tag='SOCIETY_ADMIN'] { background: var(--color-tag-admin); }
    .tag[data-tag='TOWER_ADMIN'] { background: var(--color-tag-tower); }
    .tag[data-tag='CHAIRMAN'] { background: var(--color-tag-chairman); }
    .tag[data-tag='SECRETARY'] { background: var(--color-tag-secretary); }
    .tag[data-tag='TREASURER'] { background: var(--color-tag-treasurer); }
    .tag[data-tag='PLUMBER'] { color: var(--color-ink); background: var(--color-tag-blue); }
    .tag[data-tag='ELECTRICIAN'] { color: var(--color-ink); background: var(--color-tag-yellow); }
    .tag[data-tag='HOUSEKEEPING'] { color: var(--color-ink); background: var(--color-tag-pink); }
    .tag[data-tag='SECURITY'] { color: var(--color-ink); background: var(--color-tag-slate); }
  `,
})
export class PersonTags {
  readonly userId = input.required<number>();
  private readonly people = inject(People);
  protected readonly tags = computed(() => this.people.tags()[this.userId()] ?? []);
}

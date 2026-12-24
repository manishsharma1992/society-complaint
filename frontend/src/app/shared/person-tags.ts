import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslocoDirective } from '@jsverse/transloco';
import { People } from '../core/people';

/** "Society admin", "Tower admin", "Chairman", "Plumber", ... each in its own colour, beside a name; nothing for most people. */
@Component({
  selector: 'app-person-tags',
  imports: [TranslocoDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<ng-container *transloco="let t">@for (tag of tags(); track tag) {&ngsp;<span class="tag" [attr.data-tag]="tag">{{ t('tag.' + tag) }}</span> }</ng-container>`,
  // Spaced by a real space, not a margin: a tag that wraps to the next line then starts at its left edge.
  styles: `
    :host { word-spacing: var(--space-2xs); }
    .tag { display: inline-block; margin-block: var(--space-3xs); word-spacing: normal; padding: 0 var(--space-xs); border-radius: var(--radius-pill); font: 500 var(--text-sm)/1.5 var(--font-body); letter-spacing: normal; vertical-align: middle; white-space: nowrap; color: var(--color-stock); background: var(--color-tag-member); }
    .tag[data-tag='SOCIETY_ADMIN'] { background: var(--color-tag-admin); }
    .tag[data-tag='TOWER_ADMIN'] { background: var(--color-tag-tower); }
    .tag[data-tag='CHAIRMAN'] { background: var(--color-tag-chairman); }
    .tag[data-tag='SECRETARY'] { background: var(--color-tag-secretary); }
    .tag[data-tag='TREASURER'] { background: var(--color-tag-treasurer); }
    .tag[data-tag='PLUMBER'] { color: var(--color-ink); background: var(--color-tag-blue); }
    .tag[data-tag='ELECTRICIAN'] { color: var(--color-ink); background: var(--color-tag-yellow); }
    .tag[data-tag='HOUSEKEEPING'] { color: var(--color-ink); background: var(--color-tag-pink); }
    .tag[data-tag='TOWER_SECURITY_DAY'] { color: var(--color-ink); background: var(--color-tag-peach); }
    .tag[data-tag='TOWER_SECURITY_NIGHT'] { color: var(--color-ink); background: var(--color-tag-lavender); }
    .tag[data-tag='COMMON_AREA_SECURITY'] { color: var(--color-ink); background: var(--color-tag-slate); }
    .tag[data-tag='GARDENER'] { color: var(--color-ink); background: var(--color-tag-green); }
  `,
})
export class PersonTags {
  readonly userId = input.required<number>();
  private readonly people = inject(People);
  protected readonly tags = computed(() => this.people.tags()[this.userId()] ?? []);
}

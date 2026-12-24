import { ChangeDetectionStrategy, Component, inject, input, linkedSignal, output, signal } from '@angular/core';
import { TranslocoDirective } from '@jsverse/transloco';
import { HlmButton } from '@spartan-ng/helm/button';
import { ComplaintsApi, Mailbox } from '../../core/complaints';
import { Tower } from '../../core/models';

/** One address, as the server accepts it. */
const ADDRESS = /^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+$/;

/**
 * Where one tower's monthly report goes. The report has staff names and hours in it, so a changed address is
 * read back before it is saved.
 */
@Component({
  selector: 'app-report-mailbox',
  imports: [TranslocoDirective, HlmButton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form *transloco="let t" novalidate (submit)="$event.preventDefault(); ask()">
      <label [for]="'mail-' + tower().id">{{ t('settings.mail.label') }}</label>
      <div class="line">
        <input [id]="'mail-' + tower().id" type="email" inputmode="email" autocomplete="off" autocapitalize="none" spellcheck="false"
               maxlength="254" [value]="draft()" [readOnly]="asking() || busy()" (input)="edit($any($event.target).value)"
               [attr.aria-invalid]="invalid() ? true : null" [attr.aria-describedby]="'mail-note-' + tower().id" />
        @if (changed() && !asking()) {
          <button hlmBtn variant="outline" size="lg" type="submit">{{ t('settings.mail.save') }}</button>
        }
      </div>
      <div [id]="'mail-note-' + tower().id">
        @if (invalid()) {
          <p class="warn" role="alert">{{ t('settings.mail.invalid') }}</p>
        } @else if (failed()) {
          <p class="warn" role="alert">{{ t('settings.failed') }}</p>
        } @else if (saved()) {
          <p class="muted" role="status">{{ t('settings.mail.saved') }}</p>
        } @else if (!draft() && !changed()) {
          <p class="muted">{{ t('settings.mail.none') }}</p>
        }
      </div>
      @if (asking()) {
        <div class="ask" role="group" [attr.aria-labelledby]="'mail-ask-' + tower().id">
          <p [id]="'mail-ask-' + tower().id" role="alert">
            {{ t(draft() ? 'settings.mail.ask' : 'settings.mail.askNone', { tower: tower().code + ' ' + tower().name, email: draft() }) }}
          </p>
          <button hlmBtn size="lg" type="button" [disabled]="busy()" (click)="save()">{{ t('settings.mail.yes') }}</button>
          <button hlmBtn variant="ghost" size="lg" type="button" [disabled]="busy()" (click)="asking.set(false)">{{ t('settings.mail.cancel') }}</button>
        </div>
      }
    </form>
  `,
  styles: `
    :host { display: block; padding-bottom: var(--space-sm); }
    label { display: block; margin-bottom: var(--space-2xs, 4px); }
    .line { display: flex; flex-wrap: wrap; gap: var(--space-xs); }
    input { flex: 1 1 14rem; min-width: 0; min-height: 48px; padding-inline: var(--space-sm); font: inherit; color: var(--color-ink);
      background: var(--color-stock); border: var(--rule-hair) solid var(--color-ink-muted); border-radius: var(--radius-input, 8px); }
    input:focus-visible { outline: 2px solid var(--color-focus); outline-offset: 2px; }
    input[aria-invalid] { border-color: var(--color-error); }
    .line button { min-height: 48px; }
    p { margin: var(--space-xs) 0 0; font-size: var(--text-sm); overflow-wrap: anywhere; }
    .muted { color: var(--color-ink-muted); }
    .warn { color: var(--color-error); }
    .ask { display: flex; flex-wrap: wrap; gap: var(--space-xs); }
    .ask p { flex-basis: 100%; font-size: inherit; }
  `,
})
export class ReportMailbox {
  readonly tower = input.required<Tower>();
  readonly email = input.required<string>();
  /** Every tower's address after a change: the page keeps them, or a redrawn field would show the old one. */
  readonly changedTo = output<Mailbox[]>();

  private readonly api = inject(ComplaintsApi);
  protected readonly draft = linkedSignal(() => this.email());
  protected readonly asking = signal(false);
  protected readonly busy = signal(false);
  protected readonly invalid = signal(false);
  protected readonly failed = signal(false);
  protected readonly saved = signal(false);

  protected changed(): boolean {
    return this.draft().trim() !== this.email();
  }

  protected edit(text: string): void {
    this.draft.set(text);
    this.invalid.set(false);
    this.failed.set(false);
    this.saved.set(false);
  }

  protected ask(): void {
    if (!this.changed() || this.asking()) return;
    const email = this.draft().trim();
    this.edit(email);
    this.invalid.set(email !== '' && !ADDRESS.test(email));
    this.asking.set(!this.invalid());
  }

  protected save(): void {
    this.busy.set(true);
    this.api.setReportMailbox(this.tower().id, this.draft()).subscribe({
      next: (all) => {
        this.changedTo.emit(all);
        this.done(this.saved);
      },
      error: () => this.done(this.failed),
    });
  }

  private done(result: typeof this.saved): void {
    this.busy.set(false);
    this.asking.set(false);
    result.set(true);
  }
}

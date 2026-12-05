import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, ElementRef, InjectionToken, Injector, afterNextRender, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { TranslocoDirective } from '@jsverse/transloco';
import { BrnInputOtp } from '@spartan-ng/brain/input-otp';
import { HlmButtonImports } from '@spartan-ng/helm/button';
import { HlmInputOtpImports } from '@spartan-ng/helm/input-otp';
import { HlmSpinnerImports } from '@spartan-ng/helm/spinner';
import { LanguageService } from '../../core/language';
import { SessionStore, WhatsAppLoginStarted } from '../../core/session';
import { HAS_COMPLAINTS } from '../../site';
import { LanguageSwitch } from '../../shared/language-switch';
import { LogoMark } from '../../shared/logo-mark';
import { LoginBrowse } from '../../shared/login-browse';

type Step = 'whatsapp' | 'phone' | 'code';

/** Feed only: a compile-time constant, so the Seva build drops these texts entirely (null there). */
export const WHATSAPP_TEXTS = new InjectionToken<Record<string, string> | null>('WHATSAPP_TEXTS', {
  factory: () =>
    HAS_COMPLAINTS
      ? null
      : {
          start: 'login.whatsapp.start',
          codeLabel: 'login.whatsapp.codeLabel',
          send: 'login.whatsapp.send',
          open: 'login.whatsapp.open',
          waiting: 'login.whatsapp.waiting',
          failed: 'login.whatsapp.failed',
          expired: 'login.whatsapp.expired',
          retry: 'login.whatsapp.retry',
          useCode: 'login.whatsapp.useCode',
        },
});

/**
 * Phone + one-time code. One card, two steps: the number, then the 6 digits (filled in by the phone's
 * SMS autofill where it can). A wrong code keeps the number; "Change number" goes back.
 */
@Component({
  selector: 'app-login-page',
  imports: [TranslocoDirective, BrnInputOtp, HlmInputOtpImports, HlmButtonImports, HlmSpinnerImports, LanguageSwitch, LogoMark, LoginBrowse],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './login.page.html',
  styleUrl: './login.page.css',
})
export default class LoginPage {
  private readonly session = inject(SessionStore);
  private readonly router = inject(Router);

  private readonly language = inject(LanguageService);
  protected wa = inject(WHATSAPP_TEXTS);
  protected readonly step = signal<Step>(this.wa ? 'whatsapp' : 'phone');
  protected readonly started = signal<WhatsAppLoginStarted | null>(null);
  /** what stopped the WhatsApp login: the code ran out, or the server refused the request */
  protected readonly problem = signal<'expired' | 'failed' | null>(null);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  protected readonly phone = signal('');
  protected readonly code = signal('');
  protected readonly sentTo = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly secondsLeft = signal(0);
  protected readonly phoneValid = computed(() => /^[6-9]\d{9}$/.test(this.phone()));

  private timer: ReturnType<typeof setInterval> | undefined;
  private poll: ReturnType<typeof setInterval> | undefined;
  private starting: Subscription | undefined;
  private checking: Subscription | undefined;
  private inFlight = false;

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      clearInterval(this.timer);
      this.stopPolling();
      this.starting?.unsubscribe();
    });
  }

  protected onPhoneInput(value: string): void {
    // keep digits only; people paste "+91 98765 43210" or "098765-43210"
    let digits = value.replace(/\D/g, '');
    if (digits.length > 10 && digits.startsWith('91')) {
      digits = digits.slice(2);
    }
    if (digits.length > 10 && digits.startsWith('0')) {
      digits = digits.slice(1);
    }
    this.phone.set(digits.slice(0, 10));
    this.error.set(null);
  }

  protected sendCode(): void {
    if (!this.phoneValid()) {
      this.error.set('errors.invalidPhone');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.session.requestCode(this.phone()).subscribe({
      next: (sent) => {
        this.busy.set(false);
        this.sentTo.set(sent.sentTo);
        this.code.set('');
        this.step.set('code');
        this.countdown(sent.resendAfterSeconds);
      },
      error: (e) => this.fail(e, 'errors.invalidPhone'),
    });
  }

  protected verify(): void {
    if (this.code().length !== 6 || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.session.verify(this.phone(), this.code()).subscribe({
      next: () => void this.router.navigate(['/']),
      error: (e) => {
        this.code.set('');
        this.fail(e, 'errors.wrongCode');
      },
    });
  }

  protected startWhatsApp(): void {
    this.busy.set(true);
    this.error.set(null);
    // problem and started stay until the answer: the retry button must stay rendered, so focus is not lost
    this.starting = this.session.startWhatsAppLogin(this.language.current()).subscribe({
      next: (started) => {
        this.busy.set(false);
        this.problem.set(null);
        this.started.set(started);
        this.poll = setInterval(() => this.checkWhatsApp(started.requestId), 2000);
        this.focusSoon();
      },
      error: (e) => {
        if (e instanceof HttpErrorResponse && e.status === 503) {
          // WhatsApp login is not available: the code form is the only way, for this visit
          this.busy.set(false);
          this.wa = null;
          this.step.set('phone');
        } else {
          this.fail(e, 'errors.network');
          this.focusSoon(); // a disabled button drops focus: put it back on the retry button
        }
      },
    });
  }

  protected useCode(): void {
    this.starting?.unsubscribe(); // a late answer must not start polling behind the code form
    this.busy.set(false);
    this.stopPolling();
    this.step.set('phone');
  }

  protected useWhatsApp(): void {
    this.started.set(null);
    this.error.set(null);
    this.step.set('whatsapp');
  }

  private checkWhatsApp(requestId: string): void {
    if (this.inFlight) {
      return; // the last check has not come back yet
    }
    this.inFlight = true;
    this.checking = this.session.whatsAppLoginStatus(requestId).subscribe({
      next: (r) => {
        this.inFlight = false;
        if (r.status === 'LOGGED_IN') {
          this.stopPolling();
          void this.router.navigate(['/']);
        } else if (r.status === 'EXPIRED') {
          this.stopWith('expired');
        }
      },
      error: (e) => {
        this.inFlight = false;
        const status = e instanceof HttpErrorResponse ? e.status : 0;
        if (status !== 0 && status < 500) {
          this.stopWith('failed'); // the server refused this request: asking again will not help
        } // else a dropped connection or a server hiccup: the next tick tries again
      },
    });
  }

  private stopWith(problem: 'expired' | 'failed'): void {
    this.stopPolling();
    this.problem.set(problem);
    this.focusSoon();
  }

  private stopPolling(): void {
    clearInterval(this.poll);
    this.poll = undefined;
    this.checking?.unsubscribe(); // an answer that arrives now is ignored
    this.inFlight = false;
  }

  /** The button that had focus is gone: move focus to the next thing to do (marked data-wa-focus). */
  private focusSoon(): void {
    afterNextRender(() => this.host.nativeElement.querySelector<HTMLElement>('[data-wa-focus]')?.focus(), { injector: this.injector });
  }

  protected changeNumber(): void {
    this.step.set('phone');
    this.error.set(null);
    clearInterval(this.timer);
    this.secondsLeft.set(0);
  }

  private countdown(seconds: number): void {
    clearInterval(this.timer);
    this.secondsLeft.set(seconds);
    this.timer = setInterval(() => {
      const left = this.secondsLeft() - 1;
      this.secondsLeft.set(Math.max(left, 0));
      if (left <= 0) {
        clearInterval(this.timer);
      }
    }, 1000);
  }

  private fail(error: unknown, fallback: string): void {
    this.busy.set(false);
    const status = error instanceof HttpErrorResponse ? error.status : 0;
    this.error.set(status === 429 ? 'errors.tooMany' : status === 0 || status >= 500 ? 'errors.network' : fallback);
  }
}

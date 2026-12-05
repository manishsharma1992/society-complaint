import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { of, throwError } from 'rxjs';
import { signal } from '@angular/core';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { LanguageService } from '../../core/language';
import { SessionStore } from '../../core/session';

import LoginPage, { WHATSAPP_TEXTS } from './login.page';

// the tests run as the Seva build, so switch the feed-only WhatsApp login on by hand
const texts = {
  start: 'login.whatsapp.start', codeLabel: 'login.whatsapp.codeLabel', send: 'login.whatsapp.send', open: 'login.whatsapp.open',
  waiting: 'login.whatsapp.waiting', expired: 'login.whatsapp.expired', retry: 'login.whatsapp.retry', useCode: 'login.whatsapp.useCode',
};

const started = { requestId: 'r1', code: 'ABCD-1234', expiresInSeconds: 600, link: 'https://wa.me/910000000000?text=ABCD-1234' };

describe('feed login page', () => {
  const session = {
    startWhatsAppLogin: vi.fn(),
    whatsAppLoginStatus: vi.fn(),
    requestCode: vi.fn(),
  };
  const navigate = vi.fn();

  function render() {
    TestBed.configureTestingModule({
      providers: [
        provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
        { provide: WHATSAPP_TEXTS, useValue: texts },
        { provide: SessionStore, useValue: session },
        { provide: Router, useValue: { navigate } },
        { provide: LanguageService, useValue: { current: signal('hi'), use: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(LoginPage);
    fixture.detectChanges();
    return fixture;
  }
  const el = (f: ReturnType<typeof render>) => f.nativeElement as HTMLElement;
  const click = async (f: ReturnType<typeof render>, text: string) => {
    const b = [...el(f).querySelectorAll('button')].find((x) => x.textContent!.includes(text))!;
    b.click();
    f.detectChanges();
    await f.whenStable();
    f.detectChanges();
  };

  beforeEach(() => {
    vi.useFakeTimers();
    vi.clearAllMocks();
  });
  afterEach(() => vi.useRealTimers());

  it('feedLoginStartsWithWhatsApp', async () => {
    session.startWhatsAppLogin.mockReturnValue(of(started));
    session.whatsAppLoginStatus.mockReturnValue(of({ status: 'PENDING' }));
    const f = render();
    expect(el(f).textContent).toContain('login.whatsapp.start');
    expect(el(f).querySelector('#phone')).toBeNull();

    await click(f, 'login.whatsapp.start');

    expect(session.startWhatsAppLogin).toHaveBeenCalledWith('hi');
    expect(el(f).textContent).toContain('ABCD-1234');
    const link = el(f).querySelector('a[target=_blank]') as HTMLAnchorElement;
    expect(link.href).toBe(started.link);
  });

  it('aConfirmedLoginGoesHome', async () => {
    session.startWhatsAppLogin.mockReturnValue(of(started));
    session.whatsAppLoginStatus.mockReturnValue(of({ status: 'LOGGED_IN' }));
    const f = render();
    await click(f, 'login.whatsapp.start');
    vi.advanceTimersByTime(2000);
    expect(session.whatsAppLoginStatus).toHaveBeenCalledWith('r1');
    expect(navigate).toHaveBeenCalledWith(['/']);
  });

  it('anExpiredCodeOffersTryAgain', async () => {
    session.startWhatsAppLogin.mockReturnValue(of(started));
    session.whatsAppLoginStatus.mockReturnValue(of({ status: 'EXPIRED' }));
    const f = render();
    await click(f, 'login.whatsapp.start');
    vi.advanceTimersByTime(2000);
    f.detectChanges();
    expect(el(f).textContent).toContain('login.whatsapp.expired');
    session.whatsAppLoginStatus.mockClear();
    vi.advanceTimersByTime(6000);
    expect(session.whatsAppLoginStatus).not.toHaveBeenCalled();

    await click(f, 'login.whatsapp.retry');
    expect(session.startWhatsAppLogin).toHaveBeenCalledTimes(2);
  });

  it('whatsAppUnavailableShowsTheCodeForm', async () => {
    session.startWhatsAppLogin.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 503 })));
    const f = render();
    await click(f, 'login.whatsapp.start');
    expect(el(f).querySelector('#phone')).not.toBeNull();
    expect(el(f).textContent).not.toContain('login.whatsapp.start');
  });

  it('theCodeFormIsOneClickAway', async () => {
    const f = render();
    await click(f, 'login.whatsapp.useCode');
    expect(el(f).querySelector('#phone')).not.toBeNull();
  });
});

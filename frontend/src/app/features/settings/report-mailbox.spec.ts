import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { ReportMailbox } from './report-mailbox';

describe('where a tower\'s monthly report goes', () => {
  function render(email: string) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
      ],
    });
    const f = TestBed.createComponent(ReportMailbox);
    f.componentRef.setInput('tower', { id: 7, code: 'B2', name: 'Radiant' });
    f.componentRef.setInput('email', email);
    f.componentInstance.changedTo.subscribe((all) => f.componentRef.setInput('email', all[0]?.email ?? '')); // as the page does
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    return {
      el,
      http: TestBed.inject(HttpTestingController),
      detect: () => f.detectChanges(),
      type: (text: string) => {
        const input = el.querySelector('input')!;
        input.value = text;
        input.dispatchEvent(new Event('input'));
        f.detectChanges();
      },
      press: (label: string) => {
        [...el.querySelectorAll('button')].find((b) => b.textContent!.trim() === label)!.click();
        f.detectChanges();
      },
    };
  }

  it('saves a new address only after asking', () => {
    const { el, http, type, press, detect } = render('old@example.org');
    expect(el.querySelector('input')!.value).toBe('old@example.org');
    expect(el.querySelector('button')).toBeNull(); // nothing to save

    type(' new@example.org ');
    press('settings.mail.save');
    http.expectNone((r) => r.method === 'PUT');
    expect(el.textContent).toContain('settings.mail.ask');
    press('settings.mail.yes');
    const put = http.expectOne((r) => r.method === 'PUT' && r.url.endsWith('/report-mailboxes/7'));
    expect(put.request.body).toEqual({ email: 'new@example.org' });
    put.flush([{ towerId: 7, email: 'new@example.org' }]);
    detect();
    expect(el.textContent).toContain('settings.mail.saved');
    expect(el.querySelector('button')).toBeNull();
    http.verify();
  });

  it('refuses what is not an address, and removes an empty one', () => {
    const { el, http, type, press } = render('old@example.org');
    type('not an address');
    press('settings.mail.save');
    expect(el.querySelector('[role=alert]')!.textContent).toContain('settings.mail.invalid');
    expect(el.querySelector('input')!.getAttribute('aria-invalid')).toBe('true');

    type('');
    press('settings.mail.save');
    expect(el.textContent).toContain('settings.mail.askNone');
    press('settings.mail.yes');
    expect(http.expectOne((r) => r.method === 'PUT').request.body).toEqual({ email: '' });
  });

  it('keeps what was typed when saving fails', () => {
    const { el, http, type, press, detect } = render('');
    type('new@example.org');
    press('settings.mail.save');
    press('settings.mail.yes');
    http.expectOne((r) => r.method === 'PUT').flush({}, { status: 500, statusText: 'no' });
    detect();
    expect(el.querySelector('[role=alert]')!.textContent).toContain('settings.failed');
    expect(el.querySelector('input')!.value).toBe('new@example.org');
  });
});

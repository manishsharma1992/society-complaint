import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { Roles } from '../../core/roles';
import SettingsPage from './settings.page';

describe('settings page', () => {
  const society = (on: boolean, off: number[] = []) => ({
    id: 1, name: 'Runwal MyCity', latitude: null, longitude: null, complaintsOffInTowers: off,
    addOns: [{ addOn: 'COMPLAINTS', available: true, on }],
  });

  function render(on: boolean) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
        { provide: Roles, useValue: { isSocietyAdmin: () => true, isPlatformOwner: () => false } },
      ],
    });
    const http = TestBed.inject(HttpTestingController);
    const f = TestBed.createComponent(SettingsPage);
    const el = f.nativeElement as HTMLElement;
    f.detectChanges();
    http.expectOne((r) => r.url.endsWith('/residency/societies/1')).flush(society(on));
    http.expectOne((r) => r.url.endsWith('/towers')).flush([{ id: 7, code: 'B2', name: 'Radiant' }]);
    f.detectChanges();
    const tick = (input: HTMLInputElement, checked: boolean) => {
      input.checked = checked;
      input.dispatchEvent(new Event('change'));
    };
    return { http, el, detect: () => f.detectChanges(), tick };
  }

  it('shows the saved address after a tower is switched off and on again', () => {
    const { http, el, detect, tick } = render(true);
    http.expectOne((r) => r.url.endsWith('/report-mailboxes')).flush([{ towerId: 7, email: 'old@example.org' }]);
    detect();
    const address = () => el.querySelector<HTMLInputElement>('input[type=email]');
    address()!.value = 'new@example.org';
    address()!.dispatchEvent(new Event('input'));
    detect();
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    detect();
    [...el.querySelectorAll('button')].find((b) => b.textContent!.trim() === 'settings.mail.yes')!.click();
    http.expectOne((r) => r.method === 'PUT').flush([{ towerId: 7, email: 'new@example.org' }]);
    detect();
    expect(el.textContent).toContain('settings.mail.saved');

    const tower = () => el.querySelector<HTMLInputElement>('.tower-list input[type=checkbox]')!;
    for (const on of [false, true]) {
      tick(tower(), on);
      http.expectOne((r) => r.url.endsWith('/add-ons/COMPLAINTS/towers/7')).flush(society(true, on ? [] : [7]));
      detect();
      expect(address() !== null).toBe(on);
    }
    expect(address()!.value).toBe('new@example.org');
  });

  it('asks for the addresses only while complaints are on', () => {
    const { http, el, detect, tick } = render(false);
    http.expectNone((r) => r.url.endsWith('/report-mailboxes'));

    tick(el.querySelector<HTMLInputElement>('input[type=checkbox]')!, true);
    http.expectOne((r) => r.url.endsWith('/add-ons/COMPLAINTS')).flush(society(true));
    detect();
    http.expectOne((r) => r.url.endsWith('/report-mailboxes')).flush([{ towerId: 7, email: 'b2@example.org' }]);
    detect();
    expect(el.querySelector<HTMLInputElement>('input[type=email]')!.value).toBe('b2@example.org');
  });
});

import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { Router } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { LanguageService } from '../../core/language';
import { ResidencyApi } from '../../core/residency';
import { SessionStore } from '../../core/session';

import RegisterPage from './register.page';

// the tests run as the Seva build, where staff may sign up; with no translations each text shows as its key
describe('sign-up page', () => {
  const session = { user: signal({ status: 'VERIFIED', claim: null, name: null }), register: vi.fn(), renew: vi.fn(), signOut: vi.fn() };
  const residency = { towers: vi.fn(), flatsInTower: vi.fn(), ensureFlatLabels: vi.fn(), flatLabels: signal({}) };

  function render() {
    TestBed.configureTestingModule({
      providers: [
        provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
        { provide: SessionStore, useValue: session },
        { provide: ResidencyApi, useValue: residency },
        { provide: Router, useValue: { navigate: vi.fn() } },
        { provide: LanguageService, useValue: { current: signal('en'), use: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(RegisterPage);
    fixture.detectChanges();
    return fixture;
  }
  const el = (f: ReturnType<typeof render>) => f.nativeElement as HTMLElement;
  const button = (f: ReturnType<typeof render>, text: string) =>
    [...el(f).querySelectorAll('button')].find((b) => b.textContent!.includes(text))!;
  const click = (f: ReturnType<typeof render>, text: string) => {
    button(f, text).click();
    f.detectChanges();
  };
  const type = (f: ReturnType<typeof render>, id: string, value: string) => {
    const input = el(f).querySelector<HTMLInputElement>(`#${id}`)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    f.detectChanges();
  };

  beforeEach(() => {
    vi.clearAllMocks();
    residency.towers.mockReturnValue(of([]));
    session.register.mockReturnValue(of({}));
  });

  it('staffSkipTheFlatAndSignUpAsStaff', () => {
    const f = render();
    click(f, 'register.staffHelp');
    type(f, 'first-name', ' ramesh  kumar ');
    const firstName = el(f).querySelector<HTMLInputElement>('#first-name')!;
    firstName.dispatchEvent(new Event('change'));
    f.detectChanges();
    expect(firstName.value).toBe('Ramesh Kumar');
    type(f, 'last-name', 'patil');
    expect(el(f).textContent).toContain('register.step');

    click(f, 'raise.next');
    expect(el(f).textContent).toContain('register.staffTitle');
    expect(el(f).textContent).not.toContain('signups.OWNER');

    click(f, 'register.send');
    expect(session.register).toHaveBeenCalledWith({ name: 'Ramesh Kumar Patil', occupancy: 'STAFF' });
  });

  it('residentsStillChooseTheirFlat', () => {
    const f = render();
    type(f, 'first-name', 'Asha');
    type(f, 'last-name', 'Patil');

    click(f, 'raise.next');
    expect(el(f).textContent).toContain('register.flatTitle');
    expect(button(f, 'raise.next').disabled).toBe(true);
  });

  it('bothNamesAreNeeded', () => {
    const f = render();
    type(f, 'first-name', 'Asha');
    expect(button(f, 'raise.next').disabled).toBe(true);
  });
});

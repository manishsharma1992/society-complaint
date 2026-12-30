import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { RegistrationsApi } from '../../core/registrations';
import { ResidencyApi } from '../../core/residency';

import SignupsPage from './signups.page';

const resident = { id: 100, phone: '+919000000007', name: 'Asha Patil', status: 'PENDING', roles: [], claim: { societyId: 1, flatId: 667, occupancy: 'OWNER' } };
const staff = { id: 101, phone: '+919000000008', name: 'Ramesh Patil', status: 'PENDING', roles: [], claim: { societyId: 1, flatId: null, occupancy: 'STAFF' } };
const towers = [{ id: 3, code: 'B1', name: 'Bliss', residentialFloors: 30 }, { id: 4, code: 'B2', name: 'Bloom', residentialFloors: 30 }];

// the tests run as the Seva build, where staff sign up; with no translations each text shows as its key
describe('sign-ups page', () => {
  const api = { pending: vi.fn(), approve: vi.fn(), reject: vi.fn() };
  const residency = { towers: vi.fn(), ensureFlatLabels: vi.fn(), flatLabels: signal({ 667: 'B2-503' }) };

  function render() {
    TestBed.configureTestingModule({
      providers: [
        provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
        { provide: RegistrationsApi, useValue: api },
        { provide: ResidencyApi, useValue: residency },
      ],
    });
    const fixture = TestBed.createComponent(SignupsPage);
    fixture.detectChanges();
    return fixture;
  }
  const card = (f: ReturnType<typeof render>, name: string) =>
    [...(f.nativeElement as HTMLElement).querySelectorAll('li')].find((li) => li.textContent!.includes(name))!;
  const button = (li: HTMLElement, text: string) => [...li.querySelectorAll('button')].find((b) => b.textContent!.includes(text))!;
  const click = (f: ReturnType<typeof render>, li: HTMLElement, text: string) => {
    button(li, text).click();
    f.detectChanges();
  };

  beforeEach(() => {
    vi.clearAllMocks();
    api.pending.mockReturnValue(of([resident, staff]));
    api.approve.mockReturnValue(of({ ...staff, status: 'ACTIVE' }));
    residency.towers.mockReturnValue(of(towers));
  });

  it('staffAreApprovedForTheTowersPicked', () => {
    const f = render();
    const li = card(f, 'Ramesh Patil');
    expect(li.textContent).toContain('role.STAFF');
    expect(li.textContent).not.toContain('signups.flat');
    expect(button(li, 'signups.approve').disabled).toBe(true);

    click(f, li, 'Bloom');
    expect(button(li, 'signups.approve').disabled).toBe(false);
    click(f, li, 'signups.approve');
    expect(api.approve).toHaveBeenCalledWith(101, [4]);
    // staff cannot raise complaints, so they get their own message
    expect(card(f, 'Ramesh Patil').querySelector('.outcome')!.textContent).toBe('signups.approvedStaff');
  });

  it('allTowersSendsAnEmptyList', () => {
    const f = render();
    const li = card(f, 'Ramesh Patil');
    click(f, li, 'signups.allTowers');
    click(f, li, 'signups.approve');
    expect(api.approve).toHaveBeenCalledWith(101, []);
  });

  it('residentsAreApprovedAsBefore', () => {
    const f = render();
    const li = card(f, 'Asha Patil');
    expect(li.textContent).toContain('role.RESIDENT');
    expect(li.textContent).toContain('B2-503');
    expect(li.textContent).not.toContain('signups.towersLabel');
    click(f, li, 'signups.approve');
    expect(api.approve).toHaveBeenCalledWith(100, undefined);
    expect(card(f, 'Asha Patil').querySelector('.outcome')!.textContent).toBe('signups.approved');
  });
});

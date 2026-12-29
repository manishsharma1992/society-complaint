import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { Roles } from '../../core/roles';
import StaffTowersPage from './staff-towers.page';

const nikhil = { user: { id: 6, name: 'Nikhil' }, towerIds: [7] };
const suresh = { user: { id: 3, name: 'Suresh' }, towerIds: [] };

function open(societyAdmin: boolean, adminTowers: number[]) {
  const manages = (id: number | null) => societyAdmin || (id !== null && adminTowers.includes(id));
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      provideHttpClient(),
      provideHttpClientTesting(),
      provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
      { provide: Roles, useValue: { isSocietyAdmin: () => societyAdmin, manages } },
    ],
  });
  const http = TestBed.inject(HttpTestingController);
  const f = TestBed.createComponent(StaffTowersPage);
  const el = f.nativeElement as HTMLElement;
  const buttons = (label: string) => [...el.querySelectorAll('button')].filter((b) => b.textContent!.trim().startsWith(label));
  const press = (label: string) => {
    buttons(label)[0].click();
    f.detectChanges();
  };
  f.detectChanges();
  http.expectOne((r) => r.url.endsWith('/towers')).flush([{ id: 3, code: 'A2', name: 'Aster' }, { id: 7, code: 'B2', name: 'Radiant' }]);
  http.expectOne((r) => r.url.endsWith('/users/staff-towers')).flush([nikhil, suresh]);
  f.detectChanges();
  return { http, f, el, buttons, press };
}

describe('staff towers page', () => {
  it('lets the society admin set all towers of someone at once, but never none', () => {
    const { http, f, el, buttons, press } = open(true, []);
    expect(buttons('staffTowers.change')).toHaveLength(2);
    press('staffTowers.change');

    press('B2');
    expect(buttons('staffTowers.save')[0].disabled).toBe(true);
    press('A2');
    press('B2');
    press('staffTowers.save');
    const put = http.expectOne((r) => r.method === 'PUT' && r.url.endsWith('/users/6/towers'));
    expect(put.request.body).toEqual({ towerIds: [3, 7] });
    put.flush({ ...nikhil, towerIds: [3, 7] });
    f.detectChanges();
    expect(el.textContent).toContain('A2, B2');

    press('staffTowers.change');
    press('signups.allTowers');
    press('staffTowers.save');
    expect(http.expectOne((r) => r.method === 'PUT').request.body).toEqual({ towerIds: [] });
  });

  it('lets a tower admin change only their own towers, and nobody who works in all', () => {
    const { buttons, press } = open(false, [7]);
    expect(buttons('staffTowers.change')).toHaveLength(1);
    press('staffTowers.change');

    expect(buttons('A2')[0].disabled).toBe(true);
    expect(buttons('B2')[0].disabled).toBe(false);
    expect(buttons('signups.allTowers')).toHaveLength(0);
  });
});

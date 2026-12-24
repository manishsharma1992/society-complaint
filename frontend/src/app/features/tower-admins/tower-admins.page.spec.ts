import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { afterEach, describe, expect, it, vi } from 'vitest';
import TowerAdminsPage from './tower-admins.page';

describe('tower admins page', () => {
  afterEach(() => vi.useRealTimers());

  it('adds and removes a tower admin, each only after asking', () => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
      ],
    });
    const http = TestBed.inject(HttpTestingController);
    const f = TestBed.createComponent(TowerAdminsPage);
    const el = f.nativeElement as HTMLElement;
    const press = (label: string) => {
      [...el.querySelectorAll('button')].find((b) => b.textContent!.trim() === label)!.click();
      f.detectChanges();
    };
    const radiant = { towerId: 7, user: { id: 3, name: 'Radiant Operations', towerAdmin: true } };
    const asha = { towerId: 7, user: { id: 8, name: 'Asha Patil', towerAdmin: true } };
    f.detectChanges();
    http.expectOne((r) => r.url.endsWith('/towers')).flush([{ id: 5, code: 'A1', name: 'Astoria' }, { id: 7, code: 'B2', name: 'Radiant' }]);
    http.expectOne((r) => r.url.endsWith('/users/tower-admins')).flush([radiant]);
    f.detectChanges();
    expect(el.querySelector('select')!.value).toBe('7');
    expect(el.textContent).toContain('Radiant Operations');

    const find = el.querySelector('input')!;
    find.value = 'asha';
    find.dispatchEvent(new Event('input'));
    vi.advanceTimersByTime(300);
    http.expectOne((r) => r.params.get('role') === 'RESIDENT' && r.params.get('name') === 'asha').flush([{ id: 8, name: 'Asha Patil' }]);
    // staff who are also residents show once; those who already manage the tower not at all
    http.expectOne((r) => r.params.get('role') === 'STAFF').flush([{ id: 8, name: 'Asha Patil' }, radiant.user]);
    f.detectChanges();
    expect([...el.querySelectorAll('.name')].map((n) => n.textContent!.replace('tag.TOWER_ADMIN', '').trim())).toEqual(['Radiant Operations', 'Asha Patil']);

    press('towerAdmins.choose');
    http.expectNone((r) => r.method === 'POST');
    press('towerAdmins.make');
    const post = http.expectOne((r) => r.method === 'POST' && r.url.endsWith('/users/8/roles'));
    expect(post.request.body).toEqual({ role: 'TOWER_ADMIN', towerId: 7 });
    post.flush({});
    http.expectOne((r) => r.url.endsWith('/users/tower-admins')).flush([radiant, asha]);
    f.detectChanges();
    expect(el.querySelectorAll('.name')).toHaveLength(2);

    press('towerAdmins.remove');
    http.expectNone((r) => r.method === 'DELETE');
    press('towerAdmins.remove'); // the confirming one: the row's own button is hidden while asking
    const del = http.expectOne((r) => r.method === 'DELETE' && r.url.endsWith('/users/3/roles'));
    expect(del.request.params.get('towerId')).toBe('7');
    del.flush({});
    http.expectOne((r) => r.url.endsWith('/users/tower-admins')).flush([asha]);
    f.detectChanges();
    expect(el.textContent).not.toContain('Radiant Operations');
    http.verify();
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { afterEach, describe, expect, it, vi } from 'vitest';
import CommitteePage from './committee.page';

describe('committee page', () => {
  afterEach(() => vi.useRealTimers());

  it('shows the committee, finds a resident and gives them a tag', () => {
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
    const f = TestBed.createComponent(CommitteePage);
    f.detectChanges();
    http.expectOne((r) => r.url.endsWith('/societies/1/committee')).flush([{ id: 7, name: 'Asha Patil', committeeTitle: 'SECRETARY' }]);
    http.expectOne((r) => r.params.get('role') === 'STAFF').flush([{ id: 3, name: 'Suresh Pawar', trade: 'PLUMBER' }, { id: 9, name: 'Anil More', trade: null, towerAdmin: true }]);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Asha Patil');
    expect(el.querySelector('.tag')!.getAttribute('data-tag')).toBe('SECRETARY');

    const find = el.querySelector('input')!;
    for (const typed of ['ro', 'rohn']) {
      find.value = typed;
      find.dispatchEvent(new Event('input'));
    }
    vi.advanceTimersByTime(300);
    // one request for what was typed last
    http.expectOne((r) => r.params.get('role') === 'RESIDENT' && r.params.get('name') === 'rohn').flush([{ id: 8, name: 'Rohan Shah', committeeTitle: null }]);
    f.detectChanges();
    el.querySelector<HTMLButtonElement>('.person')!.click();
    f.detectChanges();
    http.expectOne((r) => r.params.get('memberId') === '8').flush([]);
    [...el.querySelectorAll('button')].find((b) => b.textContent!.includes('tag.CHAIRMAN'))!.click();
    const put = http.expectOne((r) => r.method === 'PUT' && r.url.endsWith('/users/8/committee'));
    expect(put.request.body).toEqual({ title: 'CHAIRMAN' });
    put.flush({ id: 8, name: 'Rohan Shah', committeeTitle: 'CHAIRMAN' });
    f.detectChanges();
    expect(el.querySelector('.tag')!.getAttribute('data-tag')).toBe('CHAIRMAN');

    find.value = '';
    find.dispatchEvent(new Event('input'));
    f.detectChanges();
    expect([...el.querySelectorAll('.name')].map((n) => n.textContent)).toEqual(['Rohan Shah', 'Asha Patil', 'Suresh Pawar', 'Anil More']);
    expect(el.textContent).toContain('tag.PLUMBER');
    expect(el.textContent).toContain('tag.TOWER_ADMIN');

    [...el.querySelectorAll<HTMLButtonElement>('.person')].at(-1)!.click();
    f.detectChanges();
    [...el.querySelectorAll('button')].find((b) => b.textContent!.includes('tag.TOWER_SECURITY_NIGHT'))!.click();
    const trade = http.expectOne((r) => r.method === 'PUT' && r.url.endsWith('/users/9/trade'));
    expect(trade.request.body).toEqual({ trade: 'TOWER_SECURITY_NIGHT' });
    trade.flush({ id: 9, name: 'Anil More', trade: 'TOWER_SECURITY_NIGHT' });
    f.detectChanges();
    expect([...el.querySelectorAll('.tag')].map((n) => n.getAttribute('data-tag'))).toContain('TOWER_SECURITY_NIGHT');
  });
});
